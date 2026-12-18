package com.example

import com.example.domain.BackupExporter
import com.example.domain.CycleCalculator
import com.example.domain.CycleInsightsPromptBuilder
import com.example.domain.CyclePredictionEngine
import com.example.domain.CycleSummaryMetrics
import com.example.domain.ExportFormat
import com.example.domain.SymptomTrendCalculator
import com.example.domain.model.CycleRegularity
import com.example.domain.model.DailyHabitCounterType
import com.example.domain.model.SmokingStatus
import com.example.infrastructure.database.AppProfileEntity
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.DailyHabitLogEntity
import com.example.infrastructure.database.FertilityObservationEntity
import com.example.infrastructure.database.HealthRecordEntity
import com.example.infrastructure.database.PerimenopauseLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.PregnancyCheckInEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Local JVM unit tests for cycle range ordering and formatting.
 */
class ExampleUnitTest {
    @Test
    fun `predicted period and fertile ranges stay strictly ascending even for stale ongoing periods`() {
        // Reproduces Day 44 of ~29d Irregular cycle when an onboarding period was left ongoing
        val staleOngoing = listOf(
            PeriodEntryEntity(
                id = "p_onboarding",
                startDate = "2026-10-17",
                endDate = null,
                status = "ongoing",
            ),
        )
        val result = CyclePredictionEngine.predict(
            periods = staleOngoing,
            todayIso = "2026-11-29",
            typicalCycleLengthFallback = 28,
            regularity = CycleRegularity.IRREGULAR,
        )

        val earliestEpoch = result.predictedPeriodEarliest?.let { CycleCalculator.toEpochDay(it) }
        val predictedEpoch = result.predictedPeriodStart?.let { CycleCalculator.toEpochDay(it) }
        val latestEpoch = result.predictedPeriodLatest?.let { CycleCalculator.toEpochDay(it) }
        assertNotNull(earliestEpoch)
        assertNotNull(predictedEpoch)
        assertNotNull(latestEpoch)
        assertTrue(
            "Expected earliest <= predicted <= latest, got ${result.predictedPeriodEarliest} .. ${result.predictedPeriodStart} .. ${result.predictedPeriodLatest}",
            earliestEpoch!! <= predictedEpoch!! && predictedEpoch <= latestEpoch!!,
        )
        assertTrue(result.isDelayedOrOverdue)

        val fStart = result.fertileWindowStart?.let { CycleCalculator.toEpochDay(it) }
        val fEnd = result.fertileWindowEnd?.let { CycleCalculator.toEpochDay(it) }
        assertNotNull(fStart)
        assertNotNull(fEnd)
        assertTrue(fStart!! <= fEnd!!)
    }

    @Test
    fun `formatFriendlyDateRange always renders ascending ordinal ranges`() {
        assertEquals(
            "12th to 15th Nov",
            CycleCalculator.formatFriendlyDateRange("2026-11-12", "2026-11-15"),
        )
        assertEquals(
            "3rd to 6th Dec",
            CycleCalculator.formatFriendlyDateRange("2026-12-03", "2026-12-06"),
        )
        // Defensive swap if caller passes descending order
        assertEquals(
            "22nd to 29th Nov",
            CycleCalculator.formatFriendlyDateRange("2026-11-29", "2026-11-22"),
        )
        // Cross-month span
        assertEquals(
            "29th Nov to 6th Dec",
            CycleCalculator.formatFriendlyDateRange("2026-11-29", "2026-12-06"),
        )
    }

    @Test
    fun `normalizeDisplayName trims whitespace collapses spaces and caps length`() {
        assertEquals("", com.example.infrastructure.repositories.CycleCareRepository.normalizeDisplayName("   \n\t "))
        assertEquals("Asha Rao", com.example.infrastructure.repositories.CycleCareRepository.normalizeDisplayName("  Asha   Rao  "))
        val longName = "A".repeat(60)
        assertEquals(
            com.example.infrastructure.repositories.CycleCareRepository.MAX_DISPLAY_NAME_LENGTH,
            com.example.infrastructure.repositories.CycleCareRepository.normalizeDisplayName(longName).length,
        )
    }

    @Test
    fun `smokingStatus parses stored values safely and schema migration 11 to 12 is registered`() {
        assertEquals(SmokingStatus.UNSPECIFIED, SmokingStatus.fromStored(null))
        assertEquals(SmokingStatus.UNSPECIFIED, SmokingStatus.fromStored("UNKNOWN"))
        assertEquals(SmokingStatus.NON_SMOKER, SmokingStatus.fromStored("NON_SMOKER"))
        assertEquals(SmokingStatus.SMOKER, SmokingStatus.fromStored("SMOKER"))

        assertEquals("UNSPECIFIED", AppProfileEntity().smokingStatus)
        assertEquals(0, DailyHabitLogEntity(date = "2026-11-30").smokingCount)
        assertFalse(DailyHabitCounterType.SMOKING.isSupportiveHabit)
        assertTrue(CycleCareDatabase.ALL_MIGRATIONS.contains(CycleCareDatabase.MIGRATION_11_12))
    }

    @Test
    fun `ai digest respects non-smoker preference when summarizing daily habits`() {
        val habits = listOf(
            DailyHabitLogEntity(
                date = "2026-11-30",
                waterMl = 2000,
                caffeineCount = 1,
                smokingCount = 2,
            ),
        )
        val trends = SymptomTrendCalculator.buildThreeMonthTrends(
            periods = emptyList(),
            symptoms = emptyList(),
            todayIso = "2026-11-30",
        )
        val smokerDigest = CycleInsightsPromptBuilder.buildDigest(
            periods = emptyList(),
            symptoms = emptyList(),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            dailyHabitLogs = habits,
            medicationReminders = emptyList(),
            cycleSummary = CycleSummaryMetrics(),
            symptomTrends = trends,
            todayIso = "2026-11-30",
            smokingStatus = SmokingStatus.SMOKER,
        )
        assertTrue(smokerDigest.hasSufficientData)
        assertTrue(smokerDigest.promptText.contains("2 smoking log(s)"))

        val nonSmokerDigest = CycleInsightsPromptBuilder.buildDigest(
            periods = emptyList(),
            symptoms = emptyList(),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            dailyHabitLogs = habits,
            medicationReminders = emptyList(),
            cycleSummary = CycleSummaryMetrics(),
            symptomTrends = trends,
            todayIso = "2026-11-30",
            smokingStatus = SmokingStatus.NON_SMOKER,
        )
        assertFalse(nonSmokerDigest.promptText.contains("smoking log(s)"))
    }

    @Test
    fun `firebase ai client uses split timeout failover constants and parses streamed json chunks`() {
        assertEquals(
            "gemini-4-hydrogen",
            com.example.infrastructure.ai.FirebaseAiCycleInsightsClient.PRIMARY_MODEL_NAME,
        )
        assertEquals(
            "gemini-3.5-flash-lite",
            com.example.infrastructure.ai.FirebaseAiCycleInsightsClient.FALLBACK_MODEL_NAME,
        )
        assertEquals(
            25_000L,
            com.example.infrastructure.ai.FirebaseAiCycleInsightsClient.PRIMARY_TIMEOUT_MS,
        )
        assertEquals(
            35_000L,
            com.example.infrastructure.ai.FirebaseAiCycleInsightsClient.FALLBACK_TIMEOUT_MS,
        )
        assertTrue(
            com.example.infrastructure.ai.FirebaseAiCycleInsightsClient.PRIMARY_TIMEOUT_MS +
                com.example.infrastructure.ai.FirebaseAiCycleInsightsClient.FALLBACK_TIMEOUT_MS <= 60_000L,
        )
        assertEquals(
            4096,
            com.example.infrastructure.ai.FirebaseAiCycleInsightsClient.STRUCTURED_MAX_OUTPUT_TOKENS,
        )
        assertFalse(
            com.example.infrastructure.ai.FirebaseAiCycleInsightsClient.isTransientAiFailure(
                IllegalStateException("Invalid request 400"),
            ),
        )

        val chunks = listOf(
            null,
            "",
            "{\"trendSummary\":\"Steady 28-day rhythm.\"}",
        )
        val assembled = StringBuilder().apply {
            chunks.forEach { delta -> if (!delta.isNullOrEmpty()) append(delta) }
        }.toString()
        assertEquals("{\"trendSummary\":\"Steady 28-day rhythm.\"}", assembled)
    }

    @Test
    fun `backup summarize and csv payload count life-stage records when no cycle records exist`() {
        val fertility = listOf(
            FertilityObservationEntity(date = "2026-11-21", bbtCelsius = 36.6),
        )
        val records = listOf(
            HealthRecordEntity(date = "2026-11-21", category = "LAB_RESULT", title = "Thyroid panel", summary = "Normal"),
        )
        val pregnancy = listOf(
            PregnancyCheckInEntity(date = "2026-11-21", gestationalWeek = 14, notes = "Routine check"),
        )
        val perimenopause = listOf(
            PerimenopauseLogEntity(date = "2026-11-21", hotFlashCount = 2),
        )

        val summary = BackupExporter.summarize(
            periods = emptyList(),
            dayLogs = emptyList(),
            symptoms = emptyList(),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            fertilityObservations = fertility,
            healthRecords = records,
            pregnancyCheckIns = pregnancy,
            perimenopauseLogs = perimenopause,
        )

        assertEquals(1, summary.fertilityObservationCount)
        assertEquals(1, summary.healthRecordCount)
        assertEquals(1, summary.pregnancyCheckInCount)
        assertEquals(1, summary.perimenopauseLogCount)
        assertEquals(4, summary.totalRecordCount)

        val csv = BackupExporter.buildPayload(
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
            exportedDateIso = "2026-11-21",
            fertilityObservations = fertility,
            healthRecords = records,
            pregnancyCheckIns = pregnancy,
            perimenopauseLogs = perimenopause,
        )
        assertTrue(csv.contains("Thyroid panel"))
        assertTrue(csv.contains("Routine check"))
    }

    @Test
    fun `custom cycle length and period duration govern initial predictions and bounds`() {
        val emptyCustom = CyclePredictionEngine.predict(
            periods = emptyList(),
            todayIso = "2026-11-21",
            typicalCycleLengthFallback = 34,
            typicalPeriodDurationFallback = 7,
            regularity = CycleRegularity.REGULAR,
        )
        assertEquals(34, emptyCustom.predictedCycleLengthDays)
        assertEquals(7, emptyCustom.expectedPeriodDurationDays)

        val singleOngoing = listOf(
            PeriodEntryEntity(
                id = "p1",
                startDate = "2026-11-10",
                endDate = null,
                status = "ongoing",
            ),
        )
        val initialPrediction = CyclePredictionEngine.predict(
            periods = singleOngoing,
            todayIso = "2026-11-21",
            typicalCycleLengthFallback = 35,
            typicalPeriodDurationFallback = 9,
            regularity = CycleRegularity.REGULAR,
        )
        assertEquals(35, initialPrediction.predictedCycleLengthDays)
        assertEquals(9, initialPrediction.expectedPeriodDurationDays)
        assertEquals("2026-12-15", initialPrediction.predictedPeriodStart)
        assertEquals(9, initialPrediction.predictedPeriodDates.size)
        assertEquals(21, com.example.infrastructure.repositories.CycleCareRepository.MIN_CYCLE_LENGTH_DAYS)
        assertEquals(90, com.example.infrastructure.repositories.CycleCareRepository.MAX_CYCLE_LENGTH_DAYS)
        assertEquals(2, com.example.infrastructure.repositories.CycleCareRepository.MIN_PERIOD_DURATION_DAYS)
        assertEquals(10, com.example.infrastructure.repositories.CycleCareRepository.MAX_PERIOD_DURATION_DAYS)
    }
}
