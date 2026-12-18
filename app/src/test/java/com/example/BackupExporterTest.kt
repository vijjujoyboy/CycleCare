package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareUiState
import com.example.application.CycleCareViewModel
import com.example.domain.BackupExporter
import com.example.domain.ExportFormat
import com.example.domain.model.CycleRegularity
import com.example.domain.model.FlowIntensity
import com.example.domain.model.PainLocation
import com.example.domain.model.PainType
import com.example.domain.model.RemedyFeedbackOption
import com.example.domain.model.SymptomCategory
import com.example.features.settings.ExportBackupScreen
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PeriodDayLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.RemedySessionEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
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
class BackupExporterTest {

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
    fun `generates valid JSON backup containing all cycle and symptom history`() {
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-11-10", endDate = "2026-11-14", status = "completed", notes = "Normal cycle"),
        )
        val dayLogs = listOf(
            PeriodDayLogEntity(id = "d1", periodEntryId = "p1", date = "2026-11-10", flow = "medium"),
        )
        val symptoms = listOf(
            SymptomLogEntity(id = "s1", date = "2026-11-10", symptomCode = SymptomCategory.CRAMPS.name, severity = 7, notes = "Morning cramps"),
        )
        val painLogs = listOf(
            PainLogEntity(id = "pl1", date = "2026-11-10", intensity = 6, location = PainLocation.LOWER_ABDOMEN.name, painType = PainType.CRAMPING.name),
        )
        val remedies = listOf(
            RemedySessionEntity(id = "r1", date = "2026-11-10", remedyCode = "heat_therapy", startedAt = 1000L, completedAt = 2000L, painBefore = 6, painAfter = 3, feedback = RemedyFeedbackOption.A_LITTLE_BETTER.name),
        )

        val jsonStr = BackupExporter.toJson(
            periods = periods,
            dayLogs = dayLogs,
            symptoms = symptoms,
            painLogs = painLogs,
            remedySessions = remedies,
            preferredLanguageCode = "en",
            typicalCycleLengthDays = 28,
            typicalPeriodDurationDays = 5,
            regularity = CycleRegularity.REGULAR,
            exportedDateIso = "2026-11-21",
        )

        val parsed = JSONObject(jsonStr)
        assertEquals(1, parsed.getInt("schemaVersion"))
        assertEquals("CycleCare", parsed.getString("app"))
        assertEquals("2026-11-21", parsed.getString("exportedDate"))
        assertEquals(1, parsed.getJSONArray("periods").length())
        assertEquals(1, parsed.getJSONArray("dailyFlowLogs").length())
        assertEquals(1, parsed.getJSONArray("symptoms").length())
        assertEquals("Morning cramps", parsed.getJSONArray("symptoms").getJSONObject(0).getString("notes"))
        assertEquals(1, parsed.getJSONArray("painLogs").length())
        assertEquals(1, parsed.getJSONArray("remedySessions").length())

        val smokingJson = BackupExporter.toJson(
            periods = periods,
            dayLogs = dayLogs,
            symptoms = symptoms,
            painLogs = painLogs,
            remedySessions = remedies,
            preferredLanguageCode = "en",
            typicalCycleLengthDays = 28,
            typicalPeriodDurationDays = 5,
            regularity = CycleRegularity.REGULAR,
            exportedDateIso = "2026-11-30",
            dailyHabitLogs = listOf(
                com.example.infrastructure.database.DailyHabitLogEntity(
                    date = "2026-11-30",
                    smokingCount = 3,
                ),
            ),
            smokingStatus = com.example.domain.model.SmokingStatus.SMOKER,
        )
        val reimported = com.example.domain.BackupImporter.parseAndValidate(smokingJson)
        assertTrue(reimported is com.example.domain.BackupImportResult.Success)
        val bundle = (reimported as com.example.domain.BackupImportResult.Success).bundle
        assertEquals(com.example.domain.model.SmokingStatus.SMOKER, bundle.smokingStatus)
        assertEquals(3, bundle.dailyHabitLogs.first().smokingCount)
    }

    @Test
    fun `generates RFC 4180 escaped CSV backup`() {
        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-11-10", endDate = "2026-11-14", status = "completed", notes = "Rest, \"warm\" tea"),
        )
        val symptoms = listOf(
            SymptomLogEntity(id = "s1", date = "2026-11-11", symptomCode = SymptomCategory.FATIGUE.name, severity = 5, notes = "Needed nap"),
        )

        val csv = BackupExporter.toCsv(
            periods = periods,
            dayLogs = emptyList(),
            symptoms = symptoms,
            painLogs = emptyList(),
            remedySessions = emptyList(),
        )

        val lines = csv.lines()
        assertEquals("record_type,date,end_date,category_or_status,intensity_or_flow,location_or_feedback,pain_after,notes", lines[0])
        assertTrue(lines.any { it.startsWith("symptom,2026-11-11,,Fatigue,5,,,Needed nap") })
        assertTrue(lines.any { it.contains("\"Rest, \"\"warm\"\" tea\"") })
    }

    @Test
    fun `exports Room database records to local CSV and JSON files via ExportBackupScreen`() {
        runBlocking {
            repository.createOrUpdatePeriodEntry(
                startDate = "2026-11-10",
                endDate = "2026-11-14",
                isOngoing = false,
                initialFlow = FlowIntensity.MEDIUM,
                notes = "Cycle backup note",
            )
            repository.createSymptomLogs(
                date = "2026-11-12",
                categories = setOf(SymptomCategory.CRAMPS, SymptomCategory.FATIGUE),
                severity = 6,
                notes = "Evening fatigue",
            )
        }

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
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
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading && viewModel.uiState.value.periods.isNotEmpty() }

        composeRule.onNodeWithTag("export_summary_card").assertIsDisplayed()
        // Default format is Encrypted (.ccbak), requiring a matching >= 6 char passphrase
        composeRule.onNodeWithTag("export_passphrase_warning").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("export_save_button").performScrollTo().assertIsNotEnabled()

        // Switch to JSON and verify unencrypted JSON preview + enabled save button
        composeRule.onNodeWithTag("export_format_json").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("export_preview_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("export_preview_card").assertTextContains("\"schemaVersion\"", substring = true)
        composeRule.onNodeWithTag("export_save_button").performScrollTo().assertIsEnabled()

        // Switch to CSV and verify preview updates
        composeRule.onNodeWithTag("export_format_csv").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("export_preview_card").assertTextContains("record_type,date,end_date", substring = true)

        // Write CSV to temp file URI via ViewModel
        val csvFile = File(context.cacheDir, "cyclecare-test-backup.csv").also { tempFiles += it }
        viewModel.exportBackupToUri(
            contentResolver = context.contentResolver,
            uri = Uri.fromFile(csvFile),
            fileName = csvFile.name,
            format = ExportFormat.CSV,
        )

        waitForCondition { csvFile.exists() && csvFile.length() > 0 && viewModel.uiState.value.exportDraft.statusMessage != null }

        val writtenCsv = csvFile.readText(Charsets.UTF_8)
        assertTrue(writtenCsv.contains("2026-11-10"))
        assertTrue(writtenCsv.contains("Cramps"))
        assertTrue(writtenCsv.contains("Evening fatigue"))
        composeRule.onNodeWithTag("export_status_banner").performScrollTo().assertIsDisplayed()

        // Write JSON to temp file URI via ViewModel
        val jsonFile = File(context.cacheDir, "cyclecare-test-backup.json").also { tempFiles += it }
        viewModel.exportBackupToUri(
            contentResolver = context.contentResolver,
            uri = Uri.fromFile(jsonFile),
            fileName = jsonFile.name,
            format = ExportFormat.JSON,
        )

        waitForCondition { jsonFile.exists() && jsonFile.length() > 0 && viewModel.uiState.value.exportDraft.statusMessage?.contains("json") == true }

        val writtenJson = JSONObject(jsonFile.readText(Charsets.UTF_8))
        assertEquals(1, writtenJson.getJSONArray("periods").length())
        assertEquals(2, writtenJson.getJSONArray("symptoms").length())
    }

    @Test
    fun `disables export when no health records are logged`() {
        composeRule.setContent {
            CycleCareTheme {
                ExportBackupScreen(
                    uiState = CycleCareUiState(isLoading = false),
                    onSelectFormat = {},
                    onExportToUri = { _, _, _ -> },
                    onExportCancelled = {},
                    onBack = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("export_empty_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("export_save_button").performScrollTo().assertIsNotEnabled()
    }
}
