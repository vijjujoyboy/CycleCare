package com.example

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.BackupExporter
import com.example.domain.BackupImportResult
import com.example.domain.BackupImporter
import com.example.domain.ExportFormat
import com.example.domain.model.CervicalMucusType
import com.example.domain.model.CycleRegularity
import com.example.domain.model.CycleTrackingMode
import com.example.domain.model.EducationArticle
import com.example.domain.model.EducationLibraryCatalog
import com.example.domain.model.FlowIntensity
import com.example.domain.model.HealthRecordCategory
import com.example.domain.model.LhTestResult
import com.example.domain.model.PregnancyCalculator
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.infrastructure.repositories.PersistenceResult
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LifeStageV2V3Test {

    private lateinit var context: Context
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = CycleCareDatabase.buildInMemory(context)
        repository = CycleCareRepository(database)
    }

    @After
    fun tearDown() {
        ShadowLooper.idleMainLooper()
        database.close()
    }

    @Test
    fun `pregnancy calculator and education catalog compute expected milestones and safety tags`() {
        val edd = PregnancyCalculator.estimateDueDateFromLmp("2026-06-01")
        assertNotNull(edd)
        val milestone = PregnancyCalculator.calculateFromDates(
            lmpDateIso = "2026-06-01",
            dueDateIso = edd,
            todayIso = "2026-09-28",
        )
        assertNotNull(milestone)
        assertEquals(17, milestone!!.gestationalWeeks)
        assertEquals(0, milestone.gestationalRemainderDays)
        assertEquals(2, milestone.trimester)

        assertTrue(EducationLibraryCatalog.articles.isNotEmpty())
        assertTrue(
            EducationLibraryCatalog.articles.all {
                it.reviewStatusTag == EducationArticle.CLINICAL_REVIEW_TAG &&
                    it.whenToSeekCare.isNotBlank()
            },
        )
    }

    @Test
    fun `life stage records persist round trip through backup and deleteAllLocalData`() = runTest {
        val store = repository.lifeStageStore
        assertTrue(store.updateTrackingMode(CycleTrackingMode.PREGNANCY) is PersistenceResult.Success)
        assertTrue(store.updatePregnancyDates("2026-06-01", "2027-03-08") is PersistenceResult.Success)
        assertTrue(
            store.saveFertilityObservation(
                date = "2026-11-10",
                bbtCelsius = 36.65,
                cervicalMucus = CervicalMucusType.EGG_WHITE,
                lhTestResult = LhTestResult.PEAK,
                notes = "Morning test",
            ) is PersistenceResult.Success,
        )
        assertTrue(
            store.saveHealthRecord(
                date = "2026-11-12",
                category = HealthRecordCategory.DOCTOR_VISIT,
                title = "Routine OB visit",
                providerName = "Dr. Nair",
                summary = "Vitals normal",
                attachmentUri = null,
            ) is PersistenceResult.Success,
        )
        assertTrue(
            store.savePregnancyCheckIn(
                date = "2026-11-14",
                gestationalWeek = 24,
                fetalMovementCount = 12,
                bloodPressureNote = "116/74",
                notes = "Feeling steady",
                warningSignFlagged = false,
            ) is PersistenceResult.Success,
        )
        assertTrue(
            store.savePerimenopauseLog(
                date = "2026-11-15",
                hotFlashCount = 2,
                nightSweatsSeverity = 3,
                sleepDisruptionSeverity = 4,
                cycleShiftNote = "Longer gap",
                notes = null,
            ) is PersistenceResult.Success,
        )

        val fertility = repository.fertilityObservationsFlow.first()
        val records = repository.healthRecordsFlow.first()
        val checkIns = repository.pregnancyCheckInsFlow.first()
        val periLogs = repository.perimenopauseLogsFlow.first()
        assertEquals(1, fertility.size)
        assertEquals(1, records.size)
        assertEquals(1, checkIns.size)
        assertEquals(1, periLogs.size)

        val json = BackupExporter.buildPayload(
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
            exportedDateIso = "2026-11-21",
            trackingMode = CycleTrackingMode.PREGNANCY,
            pregnancyLmpDate = "2026-06-01",
            pregnancyDueDate = "2027-03-08",
            fertilityObservations = fertility,
            healthRecords = records,
            pregnancyCheckIns = checkIns,
            perimenopauseLogs = periLogs,
        )
        val parsed = BackupImporter.parseAndValidate(json)
        assertTrue(parsed is BackupImportResult.Success)
        val bundle = (parsed as BackupImportResult.Success).bundle
        assertEquals(CycleTrackingMode.PREGNANCY, bundle.trackingMode)
        assertEquals(1, bundle.fertilityObservations.size)
        assertEquals(1, bundle.healthRecords.size)
        assertEquals(1, bundle.pregnancyCheckIns.size)
        assertEquals(1, bundle.perimenopauseLogs.size)

        repository.deleteAllLocalData()
        assertTrue(repository.fertilityObservationsFlow.first().isEmpty())
        assertTrue(repository.healthRecordsFlow.first().isEmpty())
        assertTrue(repository.pregnancyCheckInsFlow.first().isEmpty())
        assertTrue(repository.perimenopauseLogsFlow.first().isEmpty())
    }

    @Test
    fun `calendar quick tracking repository methods toggle flow and symptoms`() = runTest {
        val viewModel = CycleCareViewModel(repository)
        try {
            assertTrue(
                repository.createOrUpdatePeriodEntry(
                    startDate = "2026-11-10",
                    endDate = "2026-11-14",
                    isOngoing = false,
                    initialFlow = FlowIntensity.MEDIUM,
                    notes = null,
                ) is PersistenceResult.Success,
            )
            assertTrue(
                repository.upsertQuickCalendarFlow("2026-11-11", FlowIntensity.HEAVY)
                    is PersistenceResult.Success,
            )
            val dayLog = repository.periodDayLogsFlow.first().firstOrNull { it.date == "2026-11-11" }
            assertEquals("heavy", dayLog?.flow)

            val added = repository.toggleQuickCalendarSymptom("2026-11-11", SymptomCategory.CRAMPS)
            assertTrue(added is PersistenceResult.Success && added.data)
            assertTrue(repository.symptomsFlow.first().any { it.date == "2026-11-11" && it.symptomCode == "CRAMPS" })

            val removed = repository.toggleQuickCalendarSymptom("2026-11-11", SymptomCategory.CRAMPS)
            assertTrue(removed is PersistenceResult.Success && !removed.data)
            assertTrue(repository.symptomsFlow.first().none { it.date == "2026-11-11" && it.symptomCode == "CRAMPS" })
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }
}
