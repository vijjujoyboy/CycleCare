package com.example

import android.app.Application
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
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.AiTrendAnalysisResult
import com.example.domain.CycleAnalyticsDigest
import com.example.domain.CycleCalculator
import com.example.domain.EntrySentimentFlag
import com.example.domain.PhaseJournalSentimentDigest
import com.example.domain.PhaseJournalSentimentJsonParser
import com.example.domain.PhaseJournalSentimentPromptBuilder
import com.example.domain.PhaseJournalSentimentResult
import com.example.domain.PhaseJournalSentimentUiState
import com.example.domain.SentimentDirection
import com.example.domain.SentimentPolarity
import com.example.domain.model.CyclePhase
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.PhaseJournalTag
import com.example.features.wellness.PhaseJournalScreen
import com.example.infrastructure.ai.CycleInsightsAiClient
import com.example.infrastructure.database.AppProfileEntity
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.PhaseJournalEntryEntity
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhaseJournalSentimentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository
    private val activeViewModels = mutableListOf<CycleCareViewModel>()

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
    }

    private fun createViewModel(aiClient: CycleInsightsAiClient): CycleCareViewModel {
        return CycleCareViewModel(repository = repository, aiClient = aiClient).also {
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
    fun `PhaseJournalSentimentPromptBuilder orders entries chronologically and PhaseJournalSentimentJsonParser parses flags`() {
        val emptyDigest = PhaseJournalSentimentPromptBuilder.buildDigest(
            entries = emptyList(),
            cycleSummary = CycleCalculator.calculateSummary(emptyList(), "2026-11-24"),
            todayIso = "2026-11-24",
        )
        assertFalse(emptyDigest.hasEntries)
        assertEquals(0, emptyDigest.entryCount)

        val newerLuteal = PhaseJournalEntryEntity(
            id = "e_newer",
            date = "2026-11-22",
            cycleDay = 24,
            phase = CyclePhase.LUTEAL.name,
            contextTag = PhaseJournalTag.WORK_STRESS.name,
            title = "Overwhelmed before presentation",
            reflectionText = "Felt tense and exhausted after back-to-back late meetings.",
            moodContext = DailyMoodOption.ANXIOUS.name,
            createdAt = 2000L,
        )
        val olderFollicular = PhaseJournalEntryEntity(
            id = "e_older",
            date = "2026-11-08",
            cycleDay = 10,
            phase = CyclePhase.FOLLICULAR.name,
            contextTag = PhaseJournalTag.SELF_CARE.name,
            title = "Bright morning walk",
            reflectionText = "Slept deeply and felt optimistic and energized after yoga.",
            moodContext = DailyMoodOption.CALM.name,
            createdAt = 1000L,
        )

        val digest = PhaseJournalSentimentPromptBuilder.buildDigest(
            entries = listOf(newerLuteal, olderFollicular),
            cycleSummary = CycleCalculator.calculateSummary(emptyList(), "2026-11-24"),
            todayIso = "2026-11-24",
        )
        assertTrue(digest.hasEntries)
        assertEquals(2, digest.entryCount)
        val olderIdx = digest.promptText.indexOf("entryId=e_older")
        val newerIdx = digest.promptText.indexOf("entryId=e_newer")
        assertTrue(olderIdx >= 0 && newerIdx > olderIdx)

        val rawJson = """
            {
              "overallPolarity": "MIXED",
              "trendDirection": "FLUCTUATING",
              "trendHeadline": "Positive follicular calm shifted to late-luteal strain",
              "trendSummary": "Earlier notes showed optimism and deep rest, while recent luteal entries flagged work overwhelm and fatigue.",
              "positiveFlags": ["2026-11-08 (Follicular): Optimistic and energized after sleep and yoga"],
              "negativeFlags": ["2026-11-22 (Luteal): Tense and exhausted around late work meetings"],
              "entryFlags": [
                {
                  "entryId": "e_older",
                  "date": "2026-11-08",
                  "phaseLabel": "Follicular phase",
                  "polarity": "POSITIVE",
                  "keyCue": "Optimistic after deep rest"
                },
                {
                  "entryId": "e_newer",
                  "date": "2026-11-22",
                  "phaseLabel": "Luteal phase",
                  "polarity": "NEGATIVE",
                  "keyCue": "Tense work overwhelm"
                }
              ],
              "supportiveSuggestion": "Protect quiet wind-down time before luteal deadlines.",
              "safetyNote": "Informational reflection summary only, not a diagnosis."
            }
        """.trimIndent()

        val parsed = PhaseJournalSentimentJsonParser.parse(rawJson)
        assertEquals(SentimentPolarity.MIXED, parsed.overallPolarity)
        assertEquals(SentimentDirection.FLUCTUATING, parsed.trendDirection)
        assertEquals(1, parsed.positiveFlags.size)
        assertEquals(1, parsed.negativeFlags.size)
        assertEquals(2, parsed.entryFlags.size)
        assertEquals(SentimentPolarity.POSITIVE, parsed.entryFlags[0].polarity)
        assertEquals(SentimentPolarity.NEGATIVE, parsed.entryFlags[1].polarity)
    }

    @Test
    fun `PhaseJournalScreen enforces opt-in handles loading error retry and flags positive and negative trends over time`() {
        runBlocking {
            database.appProfileDao().upsertProfile(
                AppProfileEntity(
                    welcomeCompleted = true,
                    onboardingCompleted = true,
                    aiInsightsEnabled = false,
                ),
            )
            repository.savePhaseJournalEntry(
                id = "pj_pos_1",
                date = "2026-11-06",
                cycleDay = 8,
                phase = CyclePhase.FOLLICULAR,
                contextTag = PhaseJournalTag.ENERGY_FLOW,
                title = "Clear head and steady energy",
                reflectionText = "Great morning walk with friends, felt grateful and upbeat.",
                moodContext = DailyMoodOption.HAPPY,
            )
            repository.savePhaseJournalEntry(
                id = "pj_neg_2",
                date = "2026-11-21",
                cycleDay = 23,
                phase = CyclePhase.LUTEAL,
                contextTag = PhaseJournalTag.WORK_STRESS,
                title = "Drained and irritable",
                reflectionText = "Heavy workload and poor sleep left me feeling discouraged and tense.",
                moodContext = DailyMoodOption.IRRITABLE,
            )
        }

        val firstGate = CompletableDeferred<Unit>()
        var callCount = 0
        var capturedPrompt = ""
        val fakeAiClient = object : CycleInsightsAiClient {
            override suspend fun analyzeTrends(digest: CycleAnalyticsDigest): AiTrendAnalysisResult {
                throw UnsupportedOperationException("Not used in sentiment test")
            }

            override suspend fun analyzePhaseJournalSentiment(
                digest: PhaseJournalSentimentDigest,
            ): PhaseJournalSentimentResult {
                callCount += 1
                capturedPrompt = digest.promptText
                if (callCount == 1) {
                    firstGate.await()
                    throw IllegalStateException("Temporary Gemini service error")
                }
                return PhaseJournalSentimentResult(
                    overallPolarity = SentimentPolarity.MIXED,
                    trendDirection = SentimentDirection.WORSENING,
                    trendHeadline = "Shift from upbeat follicular notes to luteal strain",
                    trendSummary = "Across Nov 6 to Nov 21, reflections moved from energized social warmth toward work stress and sleep-linked irritability.",
                    positiveFlags = listOf("Nov 6 · Follicular: Upbeat, grateful mood after morning walk"),
                    negativeFlags = listOf("Nov 21 · Luteal: Workload and poor sleep flagged emotional strain"),
                    entryFlags = listOf(
                        EntrySentimentFlag(
                            entryId = "pj_pos_1",
                            date = "2026-11-06",
                            phaseLabel = "Follicular phase",
                            polarity = SentimentPolarity.POSITIVE,
                            keyCue = "Grateful and upbeat",
                        ),
                        EntrySentimentFlag(
                            entryId = "pj_neg_2",
                            date = "2026-11-21",
                            phaseLabel = "Luteal phase",
                            polarity = SentimentPolarity.NEGATIVE,
                            keyCue = "Discouraged and tense",
                        ),
                    ),
                    supportiveSuggestion = "Try a lighter evening schedule and extra rest during late luteal days.",
                    safetyNote = "Informational reflection trends only — not a medical or mental health diagnosis.",
                )
            }
        }

        val viewModel = createViewModel(fakeAiClient)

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
                        onToggleAiInsights = viewModel::setAiInsightsEnabled,
                        onAnalyzeSentiment = viewModel::analyzePhaseJournalSentiment,
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading && viewModel.uiState.value.phaseJournalEntries.size == 2 }

        // Blocked while opt-in is false
        viewModel.analyzePhaseJournalSentiment()
        assertEquals(0, callCount)
        assertTrue(viewModel.uiState.value.phaseJournalSentimentState is PhaseJournalSentimentUiState.Error)

        // Reset opt-in via UI button
        composeRule.onNodeWithTag("phase_journal_sentiment_disabled_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phase_journal_sentiment_enable_button").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.aiInsightsEnabled }

        // Start sentiment analysis -> verify Loading state
        composeRule.onNodeWithTag("phase_journal_sentiment_analyze_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        waitForCondition { viewModel.uiState.value.phaseJournalSentimentState is PhaseJournalSentimentUiState.Loading }
        composeRule.onNodeWithTag("phase_journal_sentiment_loading").performScrollTo().assertIsDisplayed()

        // Release first call -> Error state + Retry button
        firstGate.complete(Unit)
        waitForCondition { viewModel.uiState.value.phaseJournalSentimentState is PhaseJournalSentimentUiState.Error }
        composeRule.onNodeWithTag("phase_journal_sentiment_error_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("phase_journal_sentiment_error_message")
            .assertTextContains("Temporary Gemini service error", substring = true)

        // Retry -> Success with positive & negative flags + per-entry badges
        composeRule.onNodeWithTag("phase_journal_sentiment_retry_button").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.phaseJournalSentimentState is PhaseJournalSentimentUiState.Success }

        assertEquals(2, callCount)
        assertTrue(capturedPrompt.contains("pj_pos_1"))
        assertTrue(capturedPrompt.contains("pj_neg_2"))

        composeRule.onNodeWithTag("phase_journal_sentiment_trend_badge")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Shift from upbeat follicular notes to luteal strain", substring = true)

        composeRule.onNodeWithTag("phase_journal_sentiment_positive_flags")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Upbeat, grateful mood", substring = true)

        composeRule.onNodeWithTag("phase_journal_sentiment_negative_flags")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Workload and poor sleep", substring = true)

        composeRule.onNodeWithTag("phase_journal_sentiment_suggestion")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("lighter evening schedule", substring = true)

        composeRule.onNodeWithTag("phase_journal_sentiment_refresh_button")
            .performScrollTo()
            .assertIsDisplayed()

        // Per-entry sentiment flags appear directly on saved history cards
        composeRule.onNodeWithTag("phase_journal_entry_pj_pos_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phase_journal_entry_sentiment_pj_pos_1")
            .assertTextContains("Grateful and upbeat", substring = true)
        composeRule.onNodeWithTag("phase_journal_entry_pj_neg_2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phase_journal_entry_sentiment_pj_neg_2")
            .assertTextContains("Discouraged and tense", substring = true)
        assertNotNull(
            (viewModel.uiState.value.phaseJournalSentimentState as PhaseJournalSentimentUiState.Success)
                .result.entryFlags.firstOrNull { it.entryId == "pj_pos_1" },
        )
    }

    @Test
    fun `PhaseJournalScreen disables sentiment analyze button when no journal entries exist`() {
        runBlocking {
            database.appProfileDao().upsertProfile(
                AppProfileEntity(
                    welcomeCompleted = true,
                    onboardingCompleted = true,
                    aiInsightsEnabled = true,
                ),
            )
        }

        val viewModel = createViewModel(
            object : CycleInsightsAiClient {
                override suspend fun analyzeTrends(digest: CycleAnalyticsDigest): AiTrendAnalysisResult {
                    throw UnsupportedOperationException()
                }
            },
        )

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
                        onToggleAiInsights = viewModel::setAiInsightsEnabled,
                        onAnalyzeSentiment = viewModel::analyzePhaseJournalSentiment,
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }

        composeRule.onNodeWithTag("phase_journal_sentiment_empty_hint").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phase_journal_sentiment_analyze_button").performScrollTo().assertIsNotEnabled()
    }
}
