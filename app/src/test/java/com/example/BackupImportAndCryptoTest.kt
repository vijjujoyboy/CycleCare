package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.BackupExporter
import com.example.domain.BackupImportErrorCode
import com.example.domain.BackupImportResult
import com.example.domain.BackupImporter
import com.example.domain.ExportFormat
import com.example.domain.ImportRestoreMode
import com.example.domain.model.AppLanguage
import com.example.domain.model.CycleRegularity
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.FlowIntensity
import com.example.domain.model.ProfileAvatarIcon
import com.example.domain.model.SymptomCategory
import com.example.features.settings.ExportBackupScreen
import com.example.features.settings.ImportBackupScreen
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.DailyHabitLogEntity
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.infrastructure.database.MedicationReminderEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.infrastructure.security.BackupCrypto
import com.example.infrastructure.security.BackupDecryptResult
import com.example.ui.theme.CycleCareTheme
import com.example.ui.theme.ThemeAppearance
import com.example.ui.theme.ThemePalette
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class BackupImportAndCryptoTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private lateinit var viewModel: CycleCareViewModel
    private val tempFiles = mutableListOf<File>()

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
        tempFiles.forEach { it.delete() }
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
    fun `BackupCrypto encrypts and decrypts with AES-256-GCM and rejects wrong passphrase or tampered ciphertext`() {
        val plaintext = """{"app":"CycleCare","schemaVersion":1,"note":"private log"}"""
        val envelope = BackupCrypto.encrypt(plaintext, "correct-horse-99")

        assertTrue(BackupCrypto.isEncryptedEnvelope(envelope))
        val obj = JSONObject(envelope)
        assertEquals(BackupCrypto.ENVELOPE_FORMAT_V1, obj.getString("format"))
        assertEquals(BackupCrypto.CIPHER_NAME, obj.getString("cipher"))
        assertEquals(BackupCrypto.KDF_NAME, obj.getString("kdf"))

        val decrypted = BackupCrypto.decrypt(envelope, "correct-horse-99")
        assertTrue(decrypted is BackupDecryptResult.Success)
        assertEquals(plaintext, (decrypted as BackupDecryptResult.Success).plaintextJson)

        val wrongPass = BackupCrypto.decrypt(envelope, "wrong-passphrase")
        assertEquals(BackupDecryptResult.WrongPassphraseOrCorrupted, wrongPass)

        // Tamper ciphertext byte
        val tamperedCipher = obj.getString("ciphertext").let { b64 ->
            val flipped = if (b64.first() == 'A') 'B' else 'A'
            flipped + b64.drop(1)
        }
        val tampered = JSONObject(envelope).put("ciphertext", tamperedCipher).toString()
        assertEquals(BackupDecryptResult.WrongPassphraseOrCorrupted, BackupCrypto.decrypt(tampered, "correct-horse-99"))
    }

    @Test
    fun `BackupImporter validates malformed JSON, unsupported version, missing passphrase, and broken foreign key without touching Room`() {
        runBlocking {
            repository.createOrUpdatePeriodEntry(
                startDate = "2026-10-01",
                endDate = "2026-10-05",
                isOngoing = false,
                initialFlow = FlowIntensity.MEDIUM,
                notes = "Keep untouched",
            )
        }

        val malformed = BackupImporter.parseAndValidate("{not valid json")
        assertTrue(malformed is BackupImportResult.Failure)
        assertEquals(BackupImportErrorCode.BACKUP_INVALID, (malformed as BackupImportResult.Failure).errorCode)

        val unsupported = BackupImporter.parseAndValidate("""{"app":"CycleCare","schemaVersion":99,"periods":[]}""")
        assertTrue(unsupported is BackupImportResult.Failure)
        assertEquals(BackupImportErrorCode.BACKUP_VERSION_UNSUPPORTED, (unsupported as BackupImportResult.Failure).errorCode)

        val encrypted = BackupCrypto.encrypt(
            BackupExporter.toJson(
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
            ),
            "my-secret-pass",
        )
        val missingPass = BackupImporter.parseAndValidate(encrypted, passphrase = "")
        assertTrue(missingPass is BackupImportResult.Failure)
        assertEquals(BackupImportErrorCode.PASSPHRASE_REQUIRED, (missingPass as BackupImportResult.Failure).errorCode)

        val wrongPass = BackupImporter.parseAndValidate(encrypted, passphrase = "bad-password")
        assertTrue(wrongPass is BackupImportResult.Failure)
        assertEquals(BackupImportErrorCode.ENCRYPTION_KEY_UNAVAILABLE, (wrongPass as BackupImportResult.Failure).errorCode)

        val brokenFkJson = """
            {
              "app": "CycleCare",
              "schemaVersion": 1,
              "exportedDate": "2026-11-23",
              "periods": [],
              "dailyFlowLogs": [
                {"id": "d1", "periodEntryId": "missing_period", "date": "2026-11-10", "flow": "MEDIUM"}
              ]
            }
        """.trimIndent()
        val brokenFk = BackupImporter.parseAndValidate(brokenFkJson)
        assertTrue(brokenFk is BackupImportResult.Failure)
        assertEquals(BackupImportErrorCode.BACKUP_INVALID, (brokenFk as BackupImportResult.Failure).errorCode)

        // Confirm existing DB record remained intact
        runBlocking {
            val periods = database.periodDao().getAllPeriodsOnce()
            assertEquals(1, periods.size)
            assertEquals("Keep untouched", periods.first().notes)
        }
    }

    @Test
    fun `Repository restoreValidatedBackup preserves daily check-ins, profile flags, and supports both REPLACE_ALL and MERGE`() {
        val originalCheckIn = DailySymptomCheckInEntity(
            date = "2026-11-18",
            mood = DailyMoodOption.TIRED.name,
            flowIntensity = DailyFlowLevel.MEDIUM.name,
            discomfortLevel = 6,
            discomfortTagsCsv = "${SymptomCategory.CRAMPS.name},${SymptomCategory.FATIGUE.name}",
            notes = "Check-in included in backup",
        )
        val payloadJson = BackupExporter.toJson(
            periods = listOf(
                PeriodEntryEntity(id = "p_imp_1", startDate = "2026-11-18", endDate = "2026-11-22", status = "completed", notes = "Imported period"),
            ),
            dayLogs = emptyList(),
            symptoms = listOf(
                SymptomLogEntity(id = "s_imp_1", date = "2026-11-18", symptomCode = SymptomCategory.CRAMPS.name, severity = 6, notes = "Cramps"),
            ),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            preferredLanguageCode = AppLanguage.TELUGU.code,
            typicalCycleLengthDays = 30,
            typicalPeriodDurationDays = 5,
            regularity = CycleRegularity.PCOS_PCOD,
            exportedDateIso = "2026-11-23",
            dailyHabitLogs = listOf(DailyHabitLogEntity(date = "2026-11-18", waterMl = 1500, walkingSteps = 5000)),
            medicationReminders = listOf(MedicationReminderEntity(id = "med_1", name = "Iron", localTime = "08:30", enabled = true)),
            dailyCheckIns = listOf(originalCheckIn),
            themeAppearance = ThemeAppearance.DARK,
            themePalette = ThemePalette.SAGE_GREEN,
            profileIcon = ProfileAvatarIcon.LEAF,
            patternAlertsEnabled = true,
            aiInsightsEnabled = false,
        )

        val parsed = BackupImporter.parseAndValidate(payloadJson)
        assertTrue(parsed is BackupImportResult.Success)
        val bundle = (parsed as BackupImportResult.Success).bundle
        assertEquals(1, bundle.dailyCheckIns.size)
        assertEquals(AppLanguage.TELUGU, bundle.preferredLanguage)
        assertEquals(ThemePalette.SAGE_GREEN, bundle.themePalette)
        assertFalse(bundle.aiInsightsEnabled ?: true)

        runBlocking {
            // Seed an unrelated period before REPLACE_ALL
            repository.createOrUpdatePeriodEntry(
                startDate = "2026-09-01",
                endDate = "2026-09-05",
                isOngoing = false,
                initialFlow = FlowIntensity.LIGHT,
                notes = "Old data to replace",
            )

            repository.restoreValidatedBackup(bundle, ImportRestoreMode.REPLACE_ALL)
            val periodsAfterReplace = database.periodDao().getAllPeriodsOnce()
            assertEquals(1, periodsAfterReplace.size)
            assertEquals("p_imp_1", periodsAfterReplace.first().id)

            val checkInAfterReplace = database.dailyCheckInDao().getCheckInByDate("2026-11-18")
            assertEquals(DailyMoodOption.TIRED.name, checkInAfterReplace?.mood)
            assertEquals(DailyFlowLevel.MEDIUM.name, checkInAfterReplace?.flowIntensity)
            assertEquals(6, checkInAfterReplace?.discomfortLevel)

            val profile = database.appProfileDao().getProfileOnce()
            assertEquals(AppLanguage.TELUGU.code, profile?.preferredLanguage)
            assertEquals(ThemePalette.SAGE_GREEN.name, profile?.themePalette)
            assertFalse(profile?.aiInsightsEnabled ?: true)

            // Now add another period locally and MERGE a backup containing p_imp_2 -> both should exist
            val mergeBundle = bundle.copy(
                periods = listOf(
                    PeriodEntryEntity(id = "p_imp_2", startDate = "2026-10-15", endDate = "2026-10-19", status = "completed", notes = "Merged period"),
                ),
                symptoms = emptyList(),
                dailyHabitLogs = emptyList(),
                medicationReminders = emptyList(),
                dailyCheckIns = emptyList(),
            )
            repository.restoreValidatedBackup(mergeBundle, ImportRestoreMode.MERGE)
            val periodsAfterMerge = database.periodDao().getAllPeriodsOnce()
            assertEquals(2, periodsAfterMerge.size)
        }
    }

    @Test
    fun `ExportBackupScreen encrypted export and ImportBackupScreen passphrase flow restore deleted Room data`() {
        runBlocking {
            repository.createOrUpdatePeriodEntry(
                startDate = "2026-11-05",
                endDate = "2026-11-09",
                isOngoing = false,
                initialFlow = FlowIntensity.MEDIUM,
                notes = "Encrypted period note",
            )
            repository.saveDailyCheckIn(
                date = "2026-11-06",
                mood = DailyMoodOption.CALM,
                flowLevel = DailyFlowLevel.LIGHT,
                categories = setOf(SymptomCategory.BLOATING),
                discomfortLevel = 3,
                notes = "Check-in to encrypt and restore",
            )
            Unit
        }

        val ccbakFile = File(context.cacheDir, "cyclecare-encrypted-test.ccbak").also { tempFiles += it }
        var showImportScreen by mutableStateOf(false)

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    if (!showImportScreen) {
                        ExportBackupScreen(
                            uiState = uiState,
                            onSelectFormat = viewModel::selectExportFormat,
                            onUpdatePassphrase = viewModel::updateExportPassphrase,
                            onUpdateConfirmPassphrase = viewModel::updateExportConfirmPassphrase,
                            onExportToUri = { uri, fileName, format ->
                                viewModel.exportBackupToUri(context.contentResolver, uri, fileName, format)
                            },
                            onExportCancelled = viewModel::reportExportCancelled,
                            onBack = {},
                        )
                    } else {
                        ImportBackupScreen(
                            uiState = uiState,
                            onLoadFileFromUri = { uri, name ->
                                viewModel.loadImportFileFromUri(context.contentResolver, uri, name)
                            },
                            onUpdatePassphrase = viewModel::updateImportPassphrase,
                            onSelectRestoreMode = viewModel::selectImportRestoreMode,
                            onExecuteImport = viewModel::executeImportBackup,
                            onBack = {},
                        )
                    }
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading && viewModel.uiState.value.dailyCheckIns.isNotEmpty() }

        composeRule.onNodeWithTag("export_passphrase_input").performScrollTo().performTextInput("secret123")
        composeRule.onNodeWithTag("export_confirm_passphrase_input").performScrollTo().performTextInput("secret123")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("export_save_button").performScrollTo().assertIsEnabled()

        viewModel.exportBackupToUri(
            contentResolver = context.contentResolver,
            uri = Uri.fromFile(ccbakFile),
            fileName = ccbakFile.name,
            format = ExportFormat.ENCRYPTED,
        )
        waitForCondition { ccbakFile.exists() && ccbakFile.length() > 0 && viewModel.uiState.value.exportDraft.statusMessage != null }
        val envelopeText = ccbakFile.readText(Charsets.UTF_8)
        assertTrue(BackupCrypto.isEncryptedEnvelope(envelopeText))
        assertFalse(envelopeText.contains("Encrypted period note"))

        // Wipe local DB and verify records are gone before restore
        runBlocking {
            repository.deleteAllLocalData()
            Unit
        }
        waitForCondition { viewModel.uiState.value.periods.isEmpty() && viewModel.uiState.value.dailyCheckIns.isEmpty() }

        // Switch to ImportBackupScreen and test wrong passphrase -> correct passphrase restore
        showImportScreen = true
        composeRule.waitForIdle()

        viewModel.loadImportFileFromUri(context.contentResolver, Uri.fromFile(ccbakFile), ccbakFile.name)
        waitForCondition { viewModel.uiState.value.importDraft.requiresPassphrase }

        composeRule.onNodeWithTag("import_selected_file_label").assertIsDisplayed()
        composeRule.onNodeWithTag("import_passphrase_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("import_restore_button").performScrollTo().assertIsNotEnabled()

        // Wrong passphrase -> error banner
        composeRule.onNodeWithTag("import_passphrase_input").performTextInput("wrong-pass")
        composeRule.onNodeWithTag("import_restore_button").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.importDraft.errorMessage != null }
        composeRule.onNodeWithTag("import_error_banner").performScrollTo().assertIsDisplayed()

        // Clear and enter correct passphrase -> atomic restore succeeds
        viewModel.updateImportPassphrase("secret123")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_restore_button").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.importDraft.statusMessage != null && viewModel.uiState.value.periods.size == 1 }

        composeRule.onNodeWithTag("import_status_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("import_status_banner").assertTextContains("Restored", substring = true)
        assertEquals(1, viewModel.uiState.value.periods.size)
        assertEquals("Encrypted period note", viewModel.uiState.value.periods.first().notes)
        assertEquals(1, viewModel.uiState.value.dailyCheckIns.size)
        assertEquals("Check-in to encrypt and restore", viewModel.uiState.value.dailyCheckIns.first().notes)
    }
}
