package com.example

import com.example.domain.CycleCalculator
import com.example.domain.CyclePredictionEngine
import com.example.domain.model.CycleRegularity
import com.example.infrastructure.database.PeriodEntryEntity
import org.junit.Assert.assertEquals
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
}
