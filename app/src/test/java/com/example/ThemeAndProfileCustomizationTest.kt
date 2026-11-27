package com.example

import android.app.Application
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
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
import com.example.domain.model.ProfileAvatarIcon
import com.example.features.home.HomeScreen
import com.example.features.settings.MyHealthScreen
import com.example.features.wellness.DailySymptomBottomSheet
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
import com.example.ui.theme.CycleCareThemeExtras
import com.example.ui.theme.ThemeAppearance
import com.example.ui.theme.ThemePalette
import com.example.ui.theme.resolveDarkTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class ThemeAndProfileCustomizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private lateinit var viewModel: CycleCareViewModel
    private val tempFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        database = CycleCareDatabase.buildInMemory(app)
        repository = CycleCareRepository(database)
        viewModel = CycleCareViewModel(repository)
    }

    @After
    fun tearDown() {
        database.close()
        tempFiles.forEach { file ->
            file.delete()
            File("${file.path}-wal").delete()
            File("${file.path}-shm").delete()
        }
        File(app.filesDir, "profile_avatars").deleteRecursively()
    }

    private fun waitForCondition(timeoutMillis: Long = 5_000, condition: () -> Boolean) {
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            ShadowLooper.idleMainLooper()
            condition()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `theme provider resolves light and dark schemes for all 5 custom palettes`() {
        val lightPrimaries = mutableMapOf<ThemePalette, Color>()
        val lightBackgrounds = mutableMapOf<ThemePalette, Color>()
        val darkBackgrounds = mutableMapOf<ThemePalette, Color>()

        var currentAppearance by mutableStateOf(ThemeAppearance.LIGHT)
        var currentPalette by mutableStateOf(ThemePalette.PLUM_IVORY)
        var capturedDarkFlag = false
        var capturedPrimary = Color.Unspecified
        var capturedBackground = Color.Unspecified

        composeRule.setContent {
            CycleCareTheme(
                appearance = currentAppearance,
                palette = currentPalette,
            ) {
                capturedDarkFlag = CycleCareThemeExtras.themeState.isDark
                capturedPrimary = MaterialTheme.colorScheme.primary
                capturedBackground = MaterialTheme.colorScheme.background
            }
        }

        ThemePalette.entries.forEach { palette ->
            currentAppearance = ThemeAppearance.LIGHT
            currentPalette = palette
            composeRule.waitForIdle()
            assertFalse("Expected light mode for $palette", capturedDarkFlag)
            lightPrimaries[palette] = capturedPrimary
            lightBackgrounds[palette] = capturedBackground

            currentAppearance = ThemeAppearance.DARK
            composeRule.waitForIdle()
            assertTrue("Expected dark mode for $palette", capturedDarkFlag)
            darkBackgrounds[palette] = capturedBackground
            assertNotEquals(
                "Light and dark backgrounds should differ for $palette",
                lightBackgrounds[palette],
                darkBackgrounds[palette],
            )
        }

        assertEquals(5, lightPrimaries.values.toSet().size)
        assertEquals(5, lightBackgrounds.values.toSet().size)
        assertEquals(5, darkBackgrounds.values.toSet().size)
    }

    @Test
    fun `my health selects dark mode custom themes and preset profile icons with Room persistence`() {
        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            val isDark = resolveDarkTheme(uiState.themeAppearance)
            CycleCareTheme(
                appearance = uiState.themeAppearance,
                palette = uiState.themePalette,
                onSetAppearance = viewModel::setThemeAppearance,
                onSetPalette = viewModel::setThemePalette,
                onToggleDarkMode = { viewModel.toggleDarkMode(isDark) },
            ) {
                if (!uiState.isLoading) {
                    MyHealthScreen(
                        uiState = uiState,
                        onSetAppearance = viewModel::setThemeAppearance,
                        onSetPalette = viewModel::setThemePalette,
                        onSelectProfileIcon = viewModel::setProfileIcon,
                        onPickProfilePhoto = { uri -> viewModel.savePickedProfilePhoto(app, uri) },
                        onClearProfilePhoto = { viewModel.clearProfilePhoto(app) },
                        onSelectLanguage = viewModel::setPreferredLanguage,
                        onSelectRegularity = viewModel::setCycleRegularity,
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

        composeRule.onNodeWithTag("profile_avatar_card").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_avatar_status").assertTextContains("Lotus", substring = true)

        // Select Moon preset icon
        composeRule.onNodeWithTag("profile_icon_moon").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.profileIcon == ProfileAvatarIcon.MOON }
        composeRule.onNodeWithTag("profile_avatar_status").assertTextContains("Moon", substring = true)

        // Enable Dark Mode
        composeRule.onNodeWithTag("theme_chip_dark").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.themeAppearance == ThemeAppearance.DARK }

        // Select Light Pink theme then Light Green theme
        composeRule.onNodeWithTag("theme_palette_blush_pink").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.themePalette == ThemePalette.BLUSH_PINK }

        composeRule.onNodeWithTag("theme_palette_sage_green").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.themePalette == ThemePalette.SAGE_GREEN }

        val persisted = runBlocking { repository.getProfileOnce() }
        assertNotNull(persisted)
        assertEquals(ThemeAppearance.DARK.name, persisted!!.themeAppearance)
        assertEquals(ThemePalette.SAGE_GREEN.name, persisted.themePalette)
        assertEquals(ProfileAvatarIcon.MOON.name, persisted.profileIconId)
    }

    @Test
    fun `picked profile photo copies to private filesDir persists and clears cleanly`() {
        val sourceImage = File.createTempFile("picked_avatar", ".jpg", app.cacheDir).also {
            tempFiles += it
            it.writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
        }

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme(
                appearance = uiState.themeAppearance,
                palette = uiState.themePalette,
            ) {
                if (!uiState.isLoading) {
                    MyHealthScreen(
                        uiState = uiState,
                        onSetAppearance = viewModel::setThemeAppearance,
                        onSetPalette = viewModel::setThemePalette,
                        onSelectProfileIcon = viewModel::setProfileIcon,
                        onPickProfilePhoto = { uri -> viewModel.savePickedProfilePhoto(app, uri) },
                        onClearProfilePhoto = { viewModel.clearProfilePhoto(app) },
                        onSelectLanguage = viewModel::setPreferredLanguage,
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

        viewModel.savePickedProfilePhoto(app, Uri.fromFile(sourceImage))
        waitForCondition { viewModel.uiState.value.profilePhotoUri != null }

        val savedUriString = viewModel.uiState.value.profilePhotoUri!!
        val copiedFile = File(Uri.parse(savedUriString).path!!)
        assertTrue(copiedFile.exists())
        assertTrue(copiedFile.absolutePath.contains("profile_avatars"))

        composeRule.onNodeWithTag("profile_clear_photo_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("profile_clear_photo_button").performClick()

        waitForCondition { viewModel.uiState.value.profilePhotoUri == null }
        assertFalse(copiedFile.exists())
        val persisted = runBlocking { repository.getProfileOnce() }
        assertNull(persisted?.profilePhotoUri)
    }

    @Test
    fun `home header and symptom sheet support avatar display and quick late-night dark mode toggle`() {
        var openedMyHealth = false
        var sheetIsDark = false

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            val isDark = resolveDarkTheme(uiState.themeAppearance)
            CycleCareTheme(
                appearance = uiState.themeAppearance,
                palette = uiState.themePalette,
                onSetAppearance = viewModel::setThemeAppearance,
                onSetPalette = viewModel::setThemePalette,
                onToggleDarkMode = { viewModel.toggleDarkMode(isDark) },
            ) {
                if (!uiState.isLoading) {
                    HomeScreen(
                        uiState = uiState,
                        onLogPeriod = {},
                        onLogSymptoms = { viewModel.openSymptomSheetForDate("2026-11-22") },
                        onOpenPainRelief = {},
                        onOpenCalendar = {},
                        onOpenMyHealth = { openedMyHealth = true },
                    )
                    if (uiState.isSymptomSheetOpen) {
                        sheetIsDark = CycleCareThemeExtras.themeState.isDark
                        DailySymptomBottomSheet(
                            selectedDateIso = uiState.symptomDraft.date,
                            draft = uiState.symptomDraft,
                            existingSymptomsForDate = emptyList(),
                            onToggleCategory = viewModel::toggleSymptomCategory,
                            onUpdateSeverity = viewModel::updateSymptomSeverity,
                            onUpdateNotes = viewModel::updateSymptomNotes,
                            onSave = viewModel::saveSymptomLog,
                            onDeleteSymptom = viewModel::deleteSymptomLog,
                            onDismiss = viewModel::closeSymptomSheet,
                        )
                    }
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }

        composeRule.onNodeWithTag("home_profile_avatar").assertIsDisplayed().performClick()
        assertTrue(openedMyHealth)

        // Toggle dark mode ON from Home header
        composeRule.onNodeWithTag("home_dark_mode_toggle").assertIsDisplayed().performClick()
        waitForCondition { viewModel.uiState.value.themeAppearance == ThemeAppearance.DARK }

        // Open DailySymptomBottomSheet and confirm dark mode is active and toggleable there too
        composeRule.onNodeWithTag("home_log_symptoms_button").performClick()
        waitForCondition { viewModel.uiState.value.isSymptomSheetOpen }
        assertTrue(sheetIsDark)

        composeRule.onNodeWithTag("symptom_sheet_dark_mode_toggle").assertIsDisplayed().performClick()
        waitForCondition { viewModel.uiState.value.themeAppearance == ThemeAppearance.LIGHT }
        assertFalse(sheetIsDark)
    }

    @Test
    fun `room migration 4 to 5 preserves existing profile and applies theme and avatar defaults`() {
        val dbFile = File.createTempFile("cyclecare_v4_test", ".db", app.cacheDir).also {
            tempFiles += it
        }
        dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(app)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(4) {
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
                                    `patternAlertsEnabled` INTEGER NOT NULL DEFAULT 1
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
                                "INSERT INTO `app_profiles` VALUES ('default_profile', 1000, 'en', 'UTC', 1, 1, 28, 5, 'REGULAR', 'DARK', NULL, 1)",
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
            assertEquals("DARK", profile!!.themeAppearance)
            assertEquals("PLUM_IVORY", profile.themePalette)
            assertEquals("BLOOM", profile.profileIconId)
            assertNull(profile.profilePhotoUri)

            val repo = CycleCareRepository(migratedDb)
            repo.updateThemePalette(ThemePalette.OCEAN_SKY)
            repo.updateProfileIcon(ProfileAvatarIcon.LEAF, clearPhoto = true)
            val updated = migratedDb.appProfileDao().getProfileOnce()
            assertEquals(ThemePalette.OCEAN_SKY.name, updated?.themePalette)
            assertEquals(ProfileAvatarIcon.LEAF.name, updated?.profileIconId)
        }
        migratedDb.close()
    }
}
