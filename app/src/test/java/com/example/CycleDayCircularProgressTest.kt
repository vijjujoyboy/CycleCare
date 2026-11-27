package com.example

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.ui.components.CycleDayCircularProgressIndicator
import com.example.ui.components.computeCycleRingGeometry
import com.example.ui.theme.CycleCareTheme
import com.example.ui.theme.ThemeAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CycleDayCircularProgressTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `computeCycleRingGeometry calculates predicted window, fertile span, and progress accurately`() {
        val midCycle = computeCycleRingGeometry(
            currentCycleDay = 15,
            predictedCycleLengthDays = 28,
            uncertaintyDays = 2,
            expectedPeriodDurationDays = 5,
            fertileWindowStartDay = 10,
            fertileWindowEndDay = 15,
        )
        assertEquals(26, midCycle.earliestWindowDay)
        assertEquals(30, midCycle.latestWindowDay)
        assertEquals(30, midCycle.totalScaleDays)
        assertEquals(15f / 30f, midCycle.progressFraction, 0.001f)
        assertEquals(5f / 30f, midCycle.periodArcSweepFraction, 0.001f)
        assertEquals(9f / 30f, midCycle.fertileArcStartFraction!!, 0.001f)
        assertEquals(6f / 30f, midCycle.fertileArcSweepFraction!!, 0.001f)
        assertEquals(25f / 30f, midCycle.predictedWindowStartFraction, 0.001f)
        assertEquals(5f / 30f, midCycle.predictedWindowSweepFraction, 0.001f)
        assertTrue(midCycle.isInFertileWindow)
        assertFalse(midCycle.isInPredictedWindow)
        assertFalse(midCycle.isPastPredictedWindow)

        val insideWindow = computeCycleRingGeometry(
            currentCycleDay = 27,
            predictedCycleLengthDays = 28,
            uncertaintyDays = 2,
        )
        assertTrue(insideWindow.isInPredictedWindow)
        assertFalse(insideWindow.isPastPredictedWindow)
        assertEquals(27f / 30f, insideWindow.progressFraction, 0.001f)

        val overdue = computeCycleRingGeometry(
            currentCycleDay = 34,
            predictedCycleLengthDays = 28,
            uncertaintyDays = 2,
            isDelayedOrOverdue = true,
        )
        assertTrue(overdue.isPastPredictedWindow)
        assertFalse(overdue.isInPredictedWindow)
        assertEquals(1f, overdue.progressFraction, 0.001f)

        val zeroGuarded = computeCycleRingGeometry(
            currentCycleDay = 0,
            predictedCycleLengthDays = 0,
            uncertaintyDays = -3,
        )
        assertEquals(1, zeroGuarded.clampedCycleDay)
        assertEquals(1, zeroGuarded.safeCycleLength)
        assertEquals(1f, zeroGuarded.progressFraction, 0.001f)
    }

    @Test
    fun `CycleDayCircularProgressIndicator displays M3 CircularProgressIndicator, fertile status, and legend`() {
        composeRule.setContent {
            CycleCareTheme {
                CycleDayCircularProgressIndicator(
                    currentCycleDay = 12,
                    predictedCycleLengthDays = 28,
                    uncertaintyDays = 2,
                    expectedPeriodDurationDays = 5,
                    fertileWindowStartDay = 10,
                    fertileWindowEndDay = 15,
                    progressTestTag = "test_cycle_ring",
                )
            }
        }

        composeRule.onNodeWithTag("test_cycle_ring")
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ProgressBarRangeInfo,
                    ProgressBarRangeInfo(current = 12f / 30f, range = 0f..1f),
                ),
            )
        composeRule.onNodeWithTag("cycle_ring_center_day_text")
            .assertIsDisplayed()
            .assertTextEquals("Day 12")
        composeRule.onNodeWithTag("cycle_ring_status_badge")
            .assertIsDisplayed()
            .assertTextEquals("Fertile")
        composeRule.onNodeWithText("of ~28d").assertIsDisplayed()
        composeRule.onNodeWithText("Predicted window: Days 26–30").assertIsDisplayed()
        composeRule.onNodeWithText("Fertile window: Days 10–15").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            "Cycle day 12 of approximately 28 days, predicted window days 26 to 30",
        ).assertIsDisplayed()
    }

    @Test
    fun `CycleDayCircularProgressIndicator highlights in-window and past-window states in dark theme`() {
        composeRule.setContent {
            CycleCareTheme(appearance = ThemeAppearance.DARK) {
                CycleDayCircularProgressIndicator(
                    currentCycleDay = 27,
                    predictedCycleLengthDays = 28,
                    uncertaintyDays = 2,
                    progressTestTag = "test_in_window_ring",
                )
            }
        }

        composeRule.onNodeWithTag("test_in_window_ring").assertIsDisplayed()
        composeRule.onNodeWithTag("cycle_ring_center_day_text").assertTextEquals("Day 27")
        composeRule.onNodeWithTag("cycle_ring_status_badge").assertTextEquals("In window")
    }

    @Test
    fun `CycleDayCircularProgressIndicator shows past-window badge when cycle is delayed`() {
        composeRule.setContent {
            CycleCareTheme {
                CycleDayCircularProgressIndicator(
                    currentCycleDay = 33,
                    predictedCycleLengthDays = 28,
                    uncertaintyDays = 2,
                    isDelayedOrOverdue = true,
                    progressTestTag = "test_overdue_ring",
                )
            }
        }

        composeRule.onNodeWithTag("test_overdue_ring")
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ProgressBarRangeInfo,
                    ProgressBarRangeInfo(current = 1f, range = 0f..1f),
                ),
            )
        composeRule.onNodeWithTag("cycle_ring_center_day_text").assertTextEquals("Day 33")
        composeRule.onNodeWithTag("cycle_ring_status_badge").assertTextEquals("Past window")
    }
}
