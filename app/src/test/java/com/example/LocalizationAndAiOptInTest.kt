package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.model.AppLanguage
import com.example.features.settings.MyHealthScreen
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalizationAndAiOptInTest {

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
        tempDbFiles.forEach { it.delete() }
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
    fun `all supported regional languages are marked ready and resolve distinct translated resources`() {
        assertTrue(AppLanguage.entries.all { it.isReady })

        val englishHome = context.getString(R.string.nav_home)
        assertEquals("Home", englishHome)

        val expectedCodes = listOf("te", "kn", "ta", "hi")
        val resolvedTitles = expectedCodes.associateWith { code ->
            val locale = Locale.forLanguageTag(code)
            val config = Configuration(context.resources.configuration).apply {
                setLocale(locale)
            }
            val localizedContext = context.createConfigurationContext(config)
            localizedContext.getString(R.string.nav_home)
        }

        resolvedTitles.forEach { (code, value) ->
            assertTrue("Expected non-blank nav_home for $code", value.isNotBlank())
            assertNotEquals("Expected translated nav_home for $code", englishHome, value)
        }
        assertEquals(4, resolvedTitles.values.toSet().size)
    }

    @Test
    fun `CycleCareTheme switches Compose stringResource locale immediately when languageCode changes`() {
        var activeLanguage by mutableStateOf(AppLanguage.ENGLISH)

        composeRule.setContent {
            CycleCareTheme(languageCode = activeLanguage.code) {
                Text(
                    text = stringResource(R.string.nav_home),
                    modifier = Modifier.testTag("localized_home_label"),
                )
            }
        }

        composeRule.onNodeWithTag("localized_home_label").assertTextEquals("Home")

        activeLanguage = AppLanguage.HINDI
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("localized_home_label").assertTextEquals("होम")

        activeLanguage = AppLanguage.TELUGU
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("localized_home_label").assertTextEquals("హోమ్")

        activeLanguage = AppLanguage.KANNADA
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("localized_home_label").assertTextEquals("ಮುಖಪುಟ")

        activeLanguage = AppLanguage.TAMIL
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("localized_home_label").assertTextEquals("முகப்பு")
    }

    @Test
    fun `Room MIGRATION_6_7 sets aiInsightsEnabled to false by default and MyHealth switch updates preference`() {
        val dbFile = File(context.cacheDir, "migration-v6-v7-test.db").also {
            it.delete()
            tempDbFiles += it
        }

        // Create a v6 database without aiInsightsEnabled column
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(6) {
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
                                "CREATE TABLE IF NOT EXISTS `daily_symptom_check_ins` (`date` TEXT NOT NULL PRIMARY KEY, `mood` TEXT, `flowIntensity` TEXT NOT NULL, `discomfortLevel` INTEGER NOT NULL, `discomfortTagsCsv` TEXT NOT NULL, `notes` TEXT, `updatedAt` INTEGER NOT NULL)",
                            )
                            db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_symptom_check_ins_updatedAt` ON `daily_symptom_check_ins` (`updatedAt`)")
                            db.execSQL(
                                "INSERT INTO `app_profiles` VALUES ('default_profile', 1000, 'en', 'UTC', 1, 1, 28, 5, 'REGULAR', 'SYSTEM', NULL, 1, 'PLUM_IVORY', 'BLOOM', NULL)",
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
            assertFalse(profile!!.aiInsightsEnabled)
        }
        migratedDb.close()

        // Also verify MyHealthScreen switch toggles aiInsightsEnabled in ViewModel
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme(languageCode = uiState.preferredLanguage.code) {
                if (!uiState.isLoading) {
                    MyHealthScreen(
                        uiState = uiState,
                        onSetAppearance = viewModel::setThemeAppearance,
                        onSetPalette = viewModel::setThemePalette,
                        onSelectProfileIcon = viewModel::setProfileIcon,
                        onPickProfilePhoto = { _ -> },
                        onClearProfilePhoto = viewModel::clearProfilePhoto,
                        onSelectLanguage = viewModel::setPreferredLanguage,
                        onSelectRegularity = viewModel::setCycleRegularity,
                        onToggleAiInsightsEnabled = viewModel::setAiInsightsEnabled,
                        onOpenOnboarding = {},
                        onOpenReminders = {},
                        onOpenExport = {},
                        onOpenImport = {},
                        onOpenDeleteAll = {},
                        onOpenPrivacySafety = {},
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }
        assertFalse(viewModel.uiState.value.aiInsightsEnabled)

        composeRule.onNodeWithTag("settings_ai_insights_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsOff()
            .performClick()

        waitForCondition { viewModel.uiState.value.aiInsightsEnabled }
        composeRule.onNodeWithTag("settings_ai_insights_switch").assertIsOn()
    }
}
