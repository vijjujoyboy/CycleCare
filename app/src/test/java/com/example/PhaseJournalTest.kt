package com.example

import android.app.Application
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.AiInsightsUiState
import com.example.domain.AiTrendAnalysisResult
import com.example.domain.BackupExporter
import com.example.domain.BackupImportResult
import com.example.domain.BackupImporter
import com.example.domain.CycleAnalyticsDigest
import com.example.domain.CycleCalculator
import com.example.domain.CycleInsightsPromptBuilder
import com.example.domain.ExportFormat
import com.example.domain.ImportRestoreMode
import com.example.domain.LifestyleRecommendation
import com.example.domain.SymptomTrendCalculator
import com.example.domain.model.CyclePhase
import com.example.domain.model.CycleRegularity
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.FlowIntensity
import com.example.domain.model.PhaseJournalTag
import com.example.features.insights.InsightsScreen
import com.example.features.wellness.PhaseJournalScreen
import com.example.infrastructure.ai.CycleInsightsAiClient
import com.example.infrastructure.database.AppProfileEntity
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.PhaseJournalEntryEntity
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.infrastructure.repositories.PersistenceResult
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhaseJournalTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private val activeViewModels = mutableListOf<CycleCareViewModel>()
    private val tempDbFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        database = CycleCareDatabase.buildInMemory(app)
        repository = CycleCareRepository(database)
    }

    @After
    fun tearDown() {
        activeViewModels.forEach { it.viewModelScope.cancel() }
        ShadowLooper.idleMainLooper()
        database.close()
        tempDbFiles.forEach { it.delete() }
    }

    private fun createViewModel(aiClient: CycleInsightsAiClient): CycleCareViewModel {
        return CycleCareViewModel(repository = repository, aiClient = aiClient).also {
            activeViewModels += it
        }
    }

    private fun createViewModel(): CycleCareViewModel {
        return CycleCareViewModel(repository = repository).also {
            activeViewModels += it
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
    fun `Room MIGRATION_7_8 creates phase_journal_entries table and preserves v7 profile and period data`() {
        val dbFile = File(app.cacheDir, "migration-v7-v8-test.db").also {
            it.delete()
            tempDbFiles += it
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(app)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(7) {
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
                                    `profilePhotoUri` TEXT,
                                    `aiInsightsEnabled` INTEGER NOT NULL DEFAULT 0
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
                                "CREATE TABLE IF NOT EXISTS `daily_symptom_check_ins` (`date` TEXT NOT NULL PRIMARY KEY, `mood` TEXT, `flowIntensity` TEXT NOT NULL, `discomfortLevel` INTEGER NOT NULL, `discomfortTagsCsv` TEXT NOT NULL, `notes` TEXT, `updatedAt` INTEGER NOT NULL)",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_symptom_check_ins_updatedAt` ON `daily_symptom_check_ins` (`updatedAt`)")
                            db.execSQL(
                                "INSERT INTO `app_profiles` VALUES ('default_profile', 1000, 'en', 'UTC', 1, 1, 28, 5, 'REGULAR', 'SYSTEM', NULL, 1, 'PLUM_IVORY', 'BLOOM', NULL, 1)",
                            )
                            db.execSQL(
                                "INSERT INTO `period_entries` VALUES ('p_v7', '2026-11-01', '2026-11-05', 'completed', 'Saved at v7', 1000, 1000)",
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
            assertTrue(profile!!.aiInsightsEnabled)
            val periods = migratedDb.periodDao().getAllPeriodsOnce()
            assertEquals(1, periods.size)
            assertEquals("p_v7", periods.first().id)

            val repo = CycleCareRepository(migratedDb)
            val saved = repo.savePhaseJournalEntry(
                date = "2026-11-22",
                cycleDay = 22,
                phase = CyclePhase.LUTEAL,
                contextTag = PhaseJournalTag.WORK_STRESS,
                title = "Deadline week",
                reflectionText = "Late nights before deadline left me feeling extra drained.",
                moodContext = DailyMoodOption.TIRED,
            )
            assertTrue(saved is PersistenceResult.Success)
            val allEntries = migratedDb.phaseJournalDao().getAllEntriesOnce()
            assertEquals(1, allEntries.size)
            assertEquals(CyclePhase.LUTEAL.name, allEntries.first().phase)
            assertEquals(PhaseJournalTag.WORK_STRESS.name, allEntries.first().contextTag)
        }
        migratedDb.close()
    }

    @Test
    fun `CycleCalculator maps MENSTRUAL FOLLICULAR OVULATORY LUTEAL and GENERAL phases accurately`() {
        val emptySummary = CycleCalculator.calculateSummary(
            periods = emptyList(),
            todayIso = "2026-11-23",
        )
        assertEquals(CyclePhase.GENERAL, emptySummary.currentPhase)

        val completedCycles = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-10-01", endDate = "2026-10-05", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-10-29", endDate = "2026-11-02", status = "completed"),
        )

        // Day 2 of current cycle (ongoing/early bleeding) -> MENSTRUAL
        val menstrualSummary = CycleCalculator.calculateSummary(
            periods = completedCycles,
            todayIso = "2026-10-30",
        )
        assertEquals(2, menstrualSummary.currentCycleDay)
        assertEquals(CyclePhase.MENSTRUAL, menstrualSummary.currentPhase)

        // Day 8 of 28-day cycle (< ovulation 14 - 2 = 12) -> FOLLICULAR
        val follicularSummary = CycleCalculator.calculateSummary(
            periods = completedCycles,
            todayIso = "2026-11-05",
        )
        assertEquals(8, follicularSummary.currentCycleDay)
        assertEquals(CyclePhase.FOLLICULAR, follicularSummary.currentPhase)

        // Day 14 of 28-day cycle -> OVULATORY
        val ovulatorySummary = CycleCalculator.calculateSummary(
            periods = completedCycles,
            todayIso = "2026-11-11",
        )
        assertEquals(14, ovulatorySummary.currentCycleDay)
        assertEquals(CyclePhase.OVULATORY, ovulatorySummary.currentPhase)

        // Day 23 of 28-day cycle -> LUTEAL
        val lutealSummary = CycleCalculator.calculateSummary(
            periods = completedCycles,
            todayIso = "2026-11-20",
        )
        assertEquals(23, lutealSummary.currentCycleDay)
        assertEquals(CyclePhase.LUTEAL, lutealSummary.currentPhase)
    }

    @Test
    fun `PhaseJournalScreen lets users apply guided prompts select context tags save edit filter and delete entries`() {
        val today = CycleCalculator.todayIsoLocal()
        val lutealPeriodStart = CycleCalculator.addDays(today, -21)!!
        val lutealPeriodEnd = CycleCalculator.addDays(lutealPeriodStart, 4)!!
        val earlierPeriodStart = CycleCalculator.addDays(lutealPeriodStart, -28)!!
        val earlierPeriodEnd = CycleCalculator.addDays(earlierPeriodStart, 4)!!

        runBlocking {
            repository.createOrUpdatePeriodEntry(
                id = "p1",
                startDate = earlierPeriodStart,
                endDate = earlierPeriodEnd,
                isOngoing = false,
                initialFlow = FlowIntensity.MEDIUM,
                notes = null,
            )
            repository.createOrUpdatePeriodEntry(
                id = "p2",
                startDate = lutealPeriodStart,
                endDate = lutealPeriodEnd,
                isOngoing = false,
                initialFlow = FlowIntensity.MEDIUM,
                notes = null,
            )
        }

        val viewModel = createViewModel()

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    PhaseJournalScreen(
                        uiState = uiState,
                        onUpdateDate = viewModel::updatePhaseJournalDate,
                        onSelectPhase = viewModel::selectPhaseJournalPhase,
                        onSelectTag = viewModel::selectPhaseJournalTag,
                        onSelectMood = viewModel::selectPhaseJournalMood,
                        onUpdateTitle = viewModel::updatePhaseJournalTitle,
                        onUpdateReflectionText = viewModel::updatePhaseJournalReflectionText,
                        onApplyPrompt = viewModel::applyPhaseJournalPrompt,
                        onSave = viewModel::savePhaseJournalEntry,
                        onCancelEdit = { viewModel.prepareNewPhaseJournal(uiState.cycleSummary.currentPhase) },
                        onEditEntry = viewModel::editPhaseJournalEntry,
                        onDeleteEntry = viewModel::deletePhaseJournalEntry,
                        onSelectFilter = viewModel::selectPhaseJournalFilter,
                        onBack = {},
                    )
                }
            }
        }

        waitForCondition {
            !viewModel.uiState.value.isLoading &&
                viewModel.uiState.value.cycleSummary.currentPhase == CyclePhase.LUTEAL
        }

        // Auto-detected phase card displays Luteal phase
        composeRule.onNodeWithTag("phase_journal_current_phase_card")
            .assertIsDisplayed()
            .assertTextContains(CyclePhase.LUTEAL.label, substring = true)

        // Tap guided prompt chip to seed composer
        composeRule.onNodeWithTag("phase_journal_prompt_chip_0").performScrollTo().performClick()
        composeRule.onNodeWithTag("phase_journal_tag_chip_${PhaseJournalTag.WORK_STRESS.name}").performScrollTo().performClick()
        composeRule.onNodeWithTag("phase_journal_mood_chip_${DailyMoodOption.ANXIOUS.name}").performScrollTo().performClick()

        composeRule.onNodeWithTag("phase_journal_title_input")
            .performScrollTo()
            .performTextInput("Sprint crunch")
        composeRule.onNodeWithTag("phase_journal_notes_input")
            .performScrollTo()
            .performTextInput("Tight project deadlines made sleep choppy.")

        composeRule.onNodeWithTag("phase_journal_save_button").performScrollTo().performClick()

        waitForCondition { viewModel.uiState.value.phaseJournalEntries.size == 1 }

        val savedEntry = viewModel.uiState.value.phaseJournalEntries.first()
        assertEquals(CyclePhase.LUTEAL.name, savedEntry.phase)
        assertEquals(PhaseJournalTag.WORK_STRESS.name, savedEntry.contextTag)
        assertEquals(DailyMoodOption.ANXIOUS.name, savedEntry.moodContext)
        assertEquals("Sprint crunch", savedEntry.title)
        assertTrue(savedEntry.reflectionText.contains("Tight project deadlines"))

        composeRule.onNodeWithTag("phase_journal_saved_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phase_journal_entry_${savedEntry.id}")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Sprint crunch", substring = true)

        // Filter to FOLLICULAR -> shows empty state; switch back to ALL -> shows entry again
        composeRule.onNodeWithTag("phase_journal_filter_${CyclePhase.FOLLICULAR.name}").performScrollTo().performClick()
        composeRule.onNodeWithTag("phase_journal_empty_state").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phase_journal_filter_all").performScrollTo().performClick()
        composeRule.onNodeWithTag("phase_journal_entry_${savedEntry.id}").performScrollTo().assertIsDisplayed()

        // Edit saved entry
        composeRule.onNodeWithTag("phase_journal_edit_${savedEntry.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("phase_journal_title_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("phase_journal_title_input").performTextInput("Calm after walk")
        composeRule.onNodeWithTag("phase_journal_save_button").performScrollTo().performClick()

        waitForCondition {
            viewModel.uiState.value.phaseJournalEntries.firstOrNull()?.title == "Calm after walk"
        }

        // Delete entry
        composeRule.onNodeWithTag("phase_journal_delete_${savedEntry.id}").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.phaseJournalEntries.isEmpty() }
        composeRule.onNodeWithTag("phase_journal_empty_state").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `BackupExporter and BackupImporter round-trip phaseJournalEntries across JSON and encrypted ccbak`() = runBlocking {
        val journal = PhaseJournalEntryEntity(
            id = "pj_roundtrip_1",
            date = "2026-11-22",
            cycleDay = 23,
            phase = CyclePhase.LUTEAL.name,
            contextTag = PhaseJournalTag.SLEEP_REST.name,
            title = "Late night sleep dip",
            reflectionText = "Only 5 hours of rest due to travel, felt extra sensitive today.",
            moodContext = DailyMoodOption.SENSITIVE.name,
            createdAt = 1_763_800_000_000L,
            updatedAt = 1_763_800_500_000L,
        )

        val encrypted = BackupExporter.buildPayload(
            format = ExportFormat.ENCRYPTED,
            periods = emptyList(),
            dayLogs = emptyList(),
            symptoms = emptyList(),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            preferredLanguageCode = "en",
            typicalCycleLengthDays = 28,
            typicalPeriodDurationDays = 5,
            regularity = CycleRegularity.REGULAR,
            exportedDateIso = "2026-11-23",
            passphrase = "safe-passphrase",
            phaseJournalEntries = listOf(journal),
        )

        val importResult = BackupImporter.parseAndValidate(
            rawContent = encrypted,
            passphrase = "safe-passphrase",
        )
        assertTrue(importResult is BackupImportResult.Success)
        val bundle = (importResult as BackupImportResult.Success).bundle
        assertEquals(1, bundle.phaseJournalEntries.size)
        assertEquals("Late night sleep dip", bundle.phaseJournalEntries.first().title)
        assertEquals(CyclePhase.LUTEAL.name, bundle.phaseJournalEntries.first().phase)

        val restoreResult = repository.restoreValidatedBackup(bundle, ImportRestoreMode.REPLACE_ALL)
        assertTrue(restoreResult is PersistenceResult.Success)
        val stored = repository.phaseJournalEntriesFlow.first()
        assertEquals(1, stored.size)
        assertEquals(journal.reflectionText, stored.first().reflectionText)
    }

    @Test
    fun `CycleInsightsPromptBuilder and InsightsScreen pass Phase Journal reflections into Gemini AI context`() {
        val today = CycleCalculator.todayIsoLocal()
        val pStart = CycleCalculator.addDays(today, -22)!!
        val pEnd = CycleCalculator.addDays(pStart, 4)!!

        val period = PeriodEntryEntity(id = "p1", startDate = pStart, endDate = pEnd, status = "completed")
        val checkIn = DailySymptomCheckInEntity(
            date = today,
            mood = DailyMoodOption.ANXIOUS.name,
            flowIntensity = DailyFlowLevel.NONE.name,
            discomfortLevel = 5,
            notes = "Chest tightness & restless morning",
        )
        val journal = PhaseJournalEntryEntity(
            id = "pj_ai_1",
            date = today,
            cycleDay = 23,
            phase = CyclePhase.LUTEAL.name,
            contextTag = PhaseJournalTag.WORK_STRESS.name,
            title = "Exam week pressure",
            reflectionText = "Preparing for Monday finals and drinking extra coffee late at night.",
            moodContext = DailyMoodOption.ANXIOUS.name,
        )

        val summary = CycleCalculator.calculateSummary(listOf(period), todayIso = today)
        val trends = SymptomTrendCalculator.buildThreeMonthTrends(listOf(period), emptyList(), todayIso = today)
        val digest = CycleInsightsPromptBuilder.buildDigest(
            periods = listOf(period),
            symptoms = emptyList(),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            dailyHabitLogs = emptyList(),
            medicationReminders = emptyList(),
            cycleSummary = summary,
            symptomTrends = trends,
            todayIso = today,
            phaseJournalEntries = listOf(journal),
            dailyCheckIns = listOf(checkIn),
        )

        assertTrue(digest.hasSufficientData)
        assertTrue(digest.promptText.contains("Phase Journal Reflections"))
        assertTrue(digest.promptText.contains("Luteal phase"))
        assertTrue(digest.promptText.contains("Exam week pressure"))
        assertTrue(digest.promptText.contains("Preparing for Monday finals"))
        assertTrue(digest.promptText.contains("Daily Mood & Flow Check-ins"))

        runBlocking {
            database.appProfileDao().upsertProfile(
                AppProfileEntity(
                    welcomeCompleted = true,
                    onboardingCompleted = true,
                    aiInsightsEnabled = true,
                ),
            )
            repository.savePhaseJournalEntry(
                id = journal.id,
                date = journal.date,
                cycleDay = journal.cycleDay,
                phase = CyclePhase.LUTEAL,
                contextTag = PhaseJournalTag.WORK_STRESS,
                title = journal.title,
                reflectionText = journal.reflectionText,
                moodContext = DailyMoodOption.ANXIOUS,
            )
        }

        var capturedDigest: CycleAnalyticsDigest? = null
        val fakeAiClient = object : CycleInsightsAiClient {
            override suspend fun analyzeTrends(digest: CycleAnalyticsDigest): AiTrendAnalysisResult {
                capturedDigest = digest
                return AiTrendAnalysisResult(
                    trendSummary = "Your anxious mood in the luteal phase coincides with late-night finals prep and caffeine.",
                    keyPatterns = listOf("Luteal journal notes link anxious mood to exam stress and late coffee."),
                    lifestyleRecommendations = listOf(
                        LifestyleRecommendation(
                            title = "Afternoon caffeine cutoff",
                            category = "Sleep & Stress",
                            recommendation = "Swap late-night coffee for warm chamomile tea during exam week.",
                            rationale = "Directly supports your luteal phase reflection around restless sleep and anxiety.",
                        ),
                    ),
                    focusForNextCycle = "Build a 15-minute study wind-down before bed during luteal days.",
                    safetyNote = "Informational lifestyle guidance only — not medical advice.",
                )
            }
        }

        val viewModel = createViewModel(fakeAiClient)

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    InsightsScreen(
                        uiState = uiState,
                        onToggleAiInsightsEnabled = viewModel::setAiInsightsEnabled,
                        onAnalyzeWithGemini = viewModel::generateAiInsights,
                    )
                }
            }
        }

        waitForCondition {
            !viewModel.uiState.value.isLoading && viewModel.uiState.value.phaseJournalEntries.size == 1
        }

        composeRule.onNodeWithTag("ai_insights_phase_context_banner")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("1 phase journal reflection", substring = true)

        composeRule.onNodeWithTag("ai_insights_generate_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()

        waitForCondition { viewModel.uiState.value.aiInsightsState is AiInsightsUiState.Success }

        assertNotNull(capturedDigest)
        assertTrue(capturedDigest!!.promptText.contains("Preparing for Monday finals"))
        composeRule.onNodeWithTag("ai_insights_summary")
            .performScrollTo()
            .assertTextContains("finals prep and caffeine", substring = true)
    }
}
