package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.CycleCalculator
import com.example.domain.model.AppLanguage
import com.example.domain.model.CycleRegularity
import com.example.domain.model.FlowIntensity
import com.example.domain.model.PainLocation
import com.example.domain.model.PainType
import com.example.domain.model.RemedyFeedbackOption
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.repositories.CycleCareErrorCode
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.infrastructure.repositories.PersistenceResult
import com.example.ui.theme.ThemeAppearance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CycleCareDatabaseTest {

    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = CycleCareDatabase.buildInMemory(context)
        repository = CycleCareRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `create read update and delete period entry cascades daily flow logs`() = runTest {
        val created = repository.createOrUpdatePeriodEntry(
            startDate = "2026-10-12",
            endDate = "2026-10-16",
            isOngoing = false,
            initialFlow = FlowIntensity.MEDIUM,
            notes = "Mild cramps",
        )
        assertTrue(created is PersistenceResult.Success)
        val periodId = (created as PersistenceResult.Success).data

        val periods = repository.periodsFlow.first()
        assertEquals(1, periods.size)
        assertEquals("2026-10-12", periods.first().startDate)
        assertEquals("completed", periods.first().status)

        val dayLogs = repository.periodDayLogsFlow.first()
        assertEquals(1, dayLogs.size)
        assertEquals("medium", dayLogs.first().flow)

        // Update existing entry
        val updated = repository.createOrUpdatePeriodEntry(
            id = periodId,
            startDate = "2026-10-12",
            endDate = "2026-10-17",
            isOngoing = false,
            initialFlow = FlowIntensity.HEAVY,
            notes = "Updated note",
        )
        assertTrue(updated is PersistenceResult.Success)
        assertEquals("2026-10-17", repository.periodsFlow.first().first().endDate)

        // Delete cascades day logs
        repository.deletePeriodEntry(periodId)
        assertTrue(repository.periodsFlow.first().isEmpty())
        assertTrue(repository.periodDayLogsFlow.first().isEmpty())
    }

    @Test
    fun `rejects spotting as new period day 1 and rejects overlapping periods`() = runTest {
        val spottingAttempt = repository.createOrUpdatePeriodEntry(
            startDate = "2026-11-10",
            endDate = null,
            isOngoing = true,
            initialFlow = FlowIntensity.SPOTTING,
            notes = null,
        )
        assertTrue(spottingAttempt is PersistenceResult.Failure)
        assertEquals(
            CycleCareErrorCode.VALIDATION_ERROR,
            (spottingAttempt as PersistenceResult.Failure).errorCode,
        )

        val valid = repository.createOrUpdatePeriodEntry(
            startDate = "2026-11-10",
            endDate = "2026-11-14",
            isOngoing = false,
            initialFlow = FlowIntensity.MEDIUM,
            notes = null,
        )
        assertTrue(valid is PersistenceResult.Success)

        val overlap = repository.createOrUpdatePeriodEntry(
            startDate = "2026-11-13",
            endDate = "2026-11-16",
            isOngoing = false,
            initialFlow = FlowIntensity.LIGHT,
            notes = null,
        )
        assertTrue(overlap is PersistenceResult.Failure)
        assertEquals(
            CycleCareErrorCode.CONFLICTING_PERIOD,
            (overlap as PersistenceResult.Failure).errorCode,
        )
    }

    @Test
    fun `logs multiple symptoms per date and deletes individual symptom`() = runTest {
        val emptyFail = repository.createSymptomLogs(
            date = "2026-11-21",
            categories = emptySet(),
            severity = 4,
            notes = null,
        )
        assertTrue(emptyFail is PersistenceResult.Failure)

        val saved = repository.createSymptomLogs(
            date = "2026-11-21",
            categories = setOf(SymptomCategory.CRAMPS, SymptomCategory.FATIGUE),
            severity = 6,
            notes = "Evening fatigue",
        )
        assertTrue(saved is PersistenceResult.Success)

        val allSymptoms = repository.symptomsFlow.first()
        assertEquals(2, allSymptoms.size)

        repository.deleteSymptomLog(allSymptoms.first().id)
        assertEquals(1, repository.symptomsFlow.first().size)
    }

    @Test
    fun `deleteAllLocalData clears all tables transactionally`() = runTest {
        repository.saveProfilePreferences(
            welcomeCompleted = true,
            onboardingCompleted = true,
            preferredLanguage = AppLanguage.ENGLISH,
            typicalCycleLengthDays = 28,
            typicalPeriodDurationDays = 5,
            regularity = CycleRegularity.REGULAR,
            themeAppearance = ThemeAppearance.LIGHT,
        )
        repository.createOrUpdatePeriodEntry(
            startDate = "2026-11-10",
            endDate = "2026-11-14",
            isOngoing = false,
            initialFlow = FlowIntensity.MEDIUM,
            notes = null,
        )
        repository.createSymptomLogs(
            date = "2026-11-12",
            categories = setOf(SymptomCategory.HEADACHE),
            severity = 5,
            notes = null,
        )
        repository.savePainLog(
            date = "2026-11-12",
            intensity = 6,
            location = PainLocation.LOWER_ABDOMEN,
            painType = PainType.CRAMPING,
        )
        repository.saveRemedySession(
            date = "2026-11-12",
            remedyCode = "heat_therapy",
            startedAt = 1000L,
            completedAt = 2000L,
            painBefore = 6,
            painAfter = 3,
            feedback = RemedyFeedbackOption.A_LITTLE_BETTER,
        )

        assertNotNull(repository.profileFlow.first())
        repository.deleteAllLocalData()

        assertNull(repository.profileFlow.first())
        assertTrue(repository.periodsFlow.first().isEmpty())
        assertTrue(repository.periodDayLogsFlow.first().isEmpty())
        assertTrue(repository.symptomsFlow.first().isEmpty())
        assertTrue(repository.painLogsFlow.first().isEmpty())
        assertTrue(repository.remedySessionsFlow.first().isEmpty())
    }

    @Test
    fun `date-only arithmetic handles leap years and cycle calculation safely`() {
        assertTrue(CycleCalculator.isValidIsoDate("2024-02-29"))
        assertFalse(CycleCalculator.isValidIsoDate("2026-02-29"))
        assertEquals(1, CycleCalculator.daysBetween("2024-02-28", "2024-02-29"))
        assertEquals("2026-12-08", CycleCalculator.addDays("2026-11-10", 28))
    }
}
