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
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareViewModel
import com.example.domain.AiInsightsJsonParser
import com.example.domain.AiInsightsUiState
import com.example.domain.AiTrendAnalysisResult
import com.example.domain.CycleAnalyticsDigest
import com.example.domain.CycleCalculator
import com.example.domain.LifestyleRecommendation
import com.example.domain.SymptomTrendCalculator
import com.example.domain.CycleInsightsPromptBuilder
import com.example.domain.model.CycleRegularity
import com.example.domain.model.RemedyFeedbackOption
import com.example.domain.model.SymptomCategory
import com.example.features.insights.InsightsScreen
import com.example.infrastructure.ai.CycleInsightsAiClient
import com.example.infrastructure.database.AppProfileEntity
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.database.DailyHabitLogEntity
import com.example.infrastructure.database.MedicationReminderEntity
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.RemedySessionEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.ui.theme.CycleCareTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiInsightsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var database: CycleCareDatabase
    private lateinit var repository: CycleCareRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        database = CycleCareDatabase.buildInMemory(app)
        repository = CycleCareRepository(database)
    }

    @After
    fun tearDown() {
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
    fun `prompt builder detects empty history and summarizes rich cycle symptom and habit data`() {
        val today = "2026-11-21"
        val emptyDigest = CycleInsightsPromptBuilder.buildDigest(
            periods = emptyList(),
            symptoms = emptyList(),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            dailyHabitLogs = emptyList(),
            medicationReminders = emptyList(),
            cycleSummary = CycleCalculator.calculateSummary(emptyList(), todayIso = today),
            symptomTrends = SymptomTrendCalculator.buildThreeMonthTrends(emptyList(), emptyList(), todayIso = today),
            todayIso = today,
        )
        assertFalse(emptyDigest.hasSufficientData)

        val periods = listOf(
            PeriodEntryEntity(id = "p1", startDate = "2026-09-20", endDate = "2026-09-24", status = "completed"),
            PeriodEntryEntity(id = "p2", startDate = "2026-10-25", endDate = "2026-10-29", status = "completed"),
        )
        val symptoms = listOf(
            SymptomLogEntity(id = "s1", date = "2026-10-24", symptomCode = SymptomCategory.CRAMPS.name, severity = 7, notes = "Morning flare"),
            SymptomLogEntity(id = "s2", date = "2026-10-24", symptomCode = SymptomCategory.MOOD.name, severity = 6),
            SymptomLogEntity(id = "s3", date = "2026-10-25", symptomCode = SymptomCategory.CRAMPS.name, severity = 8),
            SymptomLogEntity(id = "s4", date = "2026-10-25", symptomCode = SymptomCategory.MOOD.name, severity = 7),
        )
        val painLogs = listOf(
            PainLogEntity(id = "pl1", date = "2026-10-25", intensity = 7, location = "LOWER_ABDOMEN", painType = "CRAMPING"),
        )
        val remedies = listOf(
            RemedySessionEntity(
                id = "r1",
                date = "2026-10-25",
                remedyCode = "heat_therapy",
                startedAt = 1_761_380_000_000L,
                completedAt = 1_761_380_900_000L,
                painBefore = 7,
                painAfter = 4,
                feedback = RemedyFeedbackOption.MUCH_BETTER.name,
            ),
        )
        val habits = listOf(
            DailyHabitLogEntity(
                date = today,
                waterMl = 1750,
                waterGoalMl = 2000,
                walkingSteps = 6400,
                runningMinutes = 20,
                stretchingMinutes = 15,
                junkFoodCount = 1,
                highSugarCount = 1,
                caffeineCount = 2,
                herbalTeaCount = 2,
                balancedMealsCount = 3,
            ),
        )
        val reminders = listOf(
            MedicationReminderEntity(id = "m1", name = "Iron", localTime = "08:30", enabled = true),
        )

        val summary = CycleCalculator.calculateSummary(
            periods = periods,
            todayIso = today,
            regularity = CycleRegularity.PCOS_PCOD,
        )
        val trends = SymptomTrendCalculator.buildThreeMonthTrends(
            periods = periods,
            symptoms = symptoms,
            todayIso = today,
            selectedCategory = SymptomCategory.CRAMPS,
            compareCategory = SymptomCategory.MOOD,
        )

        val richDigest = CycleInsightsPromptBuilder.buildDigest(
            periods = periods,
            symptoms = symptoms,
            painLogs = painLogs,
            remedySessions = remedies,
            dailyHabitLogs = habits,
            medicationReminders = reminders,
            cycleSummary = summary,
            symptomTrends = trends,
            todayIso = today,
        )

        assertTrue(richDigest.hasSufficientData)
        assertEquals(CycleRegularity.PCOS_PCOD, richDigest.regularity)
        assertTrue(richDigest.promptText.contains("PCOS / PCOD"))
        assertTrue(richDigest.promptText.contains("Cramps vs Mood overlap"))
        assertTrue(richDigest.promptText.contains("1750 ml / 2000 ml"))
        assertTrue(richDigest.promptText.contains("6400 steps"))
        assertTrue(richDigest.promptText.contains("1 junk food"))
        assertTrue(richDigest.promptText.contains("Heat therapy"))
        assertTrue(richDigest.promptText.contains("do NOT give dosage advice"))
    }

    @Test
    fun `json parser parses structured Gemini response and validates required summary`() {
        val rawJson = """
            {
              "trendSummary": "Over the past three months your cramps and mood shifts peaked together right before flow started.",
              "keyPatterns": [
                "Cramps and mood overlapped on 2 days around late October.",
                "Hydration averaged 1750 ml and walking averaged 6400 steps."
              ],
              "lifestyleRecommendations": [
                {
                  "title": "Pre-period hydration boost",
                  "category": "Nutrition & Hydration",
                  "recommendation": "Keep a 500 ml bottle nearby during days 1–5 pre-period.",
                  "rationale": "Consistent fluids paired well with your warm tea logs."
                },
                {
                  "title": "Gentle evening walk",
                  "category": "Movement",
                  "recommendation": "Aim for a 15-minute relaxed walk on cramp days.",
                  "rationale": "Light movement complements your heat therapy relief sessions."
                }
              ],
              "focusForNextCycle": "Prepare your warm compress and herbal tea 2 days before your estimated cycle window.",
              "safetyNote": "Informational lifestyle guidance only — not medical advice."
            }
        """.trimIndent()

        val parsed = AiInsightsJsonParser.parse(rawJson)
        assertEquals(
            "Over the past three months your cramps and mood shifts peaked together right before flow started.",
            parsed.trendSummary,
        )
        assertEquals(2, parsed.keyPatterns.size)
        assertEquals(2, parsed.lifestyleRecommendations.size)
        assertEquals("Nutrition & Hydration", parsed.lifestyleRecommendations[0].category)
        assertEquals("Movement", parsed.lifestyleRecommendations[1].category)
        assertTrue(parsed.focusForNextCycle.contains("warm compress"))
    }

    @Test
    fun `InsightsScreen shows disabled CTA when empty and guards direct analyze call`() {
        var clientInvocations = 0
        val fakeClient = object : CycleInsightsAiClient {
            override suspend fun analyzeTrends(digest: CycleAnalyticsDigest): AiTrendAnalysisResult {
                clientInvocations++
                error("Should not invoke AI when Room has no logged data")
            }
        }
        val viewModel = CycleCareViewModel(repository = repository, aiClient = fakeClient)

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    InsightsScreen(
                        uiState = uiState,
                        onToggleAiInsightsEnabled = viewModel::setAiInsightsEnabled,
                        onAnalyzeWithGemini = viewModel::generateAiInsights,
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading }
        composeRule.onNodeWithTag("ai_insights_card").performScrollTo().assertIsDisplayed()
        // Off by default: disabled card is shown and remote invocation is blocked
        composeRule.onNodeWithTag("ai_insights_disabled_card").performScrollTo().assertIsDisplayed()
        viewModel.generateAiInsights()
        waitForCondition { viewModel.uiState.value.aiInsightsState is AiInsightsUiState.Error }
        assertEquals(0, clientInvocations)

        // Opt in explicitly via enable CTA -> now shows empty-data hint and disabled Analyze CTA
        composeRule.onNodeWithTag("ai_insights_enable_button").performScrollTo().performClick()
        waitForCondition { viewModel.uiState.value.aiInsightsEnabled }
        composeRule.onNodeWithTag("ai_insights_empty_hint").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ai_insights_generate_button").performScrollTo().assertIsNotEnabled()

        viewModel.generateAiInsights()
        waitForCondition { viewModel.uiState.value.aiInsightsState is AiInsightsUiState.Error }
        assertEquals(0, clientInvocations)
        composeRule.onNodeWithTag("ai_insights_error_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `InsightsScreen transitions loading to error and recovers on retry to display Gemini recommendations`() {
        val todayIso = CycleCalculator.todayIsoLocal()
        val p2Start = CycleCalculator.addDays(todayIso, -8)!!
        val p2End = CycleCalculator.addDays(p2Start, 4)!!
        val p1Start = CycleCalculator.addDays(p2Start, -29)!!
        val p1End = CycleCalculator.addDays(p1Start, 4)!!

        runBlocking {
            database.appProfileDao().upsertProfile(
                AppProfileEntity(
                    welcomeCompleted = true,
                    onboardingCompleted = true,
                    regularity = CycleRegularity.REGULAR.name,
                    aiInsightsEnabled = true,
                ),
            )
            database.periodDao().upsertPeriod(PeriodEntryEntity(id = "p1", startDate = p1Start, endDate = p1End, status = "completed"))
            database.periodDao().upsertPeriod(PeriodEntryEntity(id = "p2", startDate = p2Start, endDate = p2End, status = "completed"))
            database.symptomDao().upsertSymptom(
                SymptomLogEntity(id = "s1", date = p2Start, symptomCode = SymptomCategory.CRAMPS.name, severity = 7),
            )
            database.symptomDao().upsertSymptom(
                SymptomLogEntity(id = "s2", date = p2Start, symptomCode = SymptomCategory.MOOD.name, severity = 6),
            )
            database.dailyHabitDao().upsertHabitLog(
                DailyHabitLogEntity(date = todayIso, waterMl = 1500, walkingSteps = 5200, junkFoodCount = 1),
            )
        }

        var attempt = 0
        var gate: CompletableDeferred<AiTrendAnalysisResult>? = null
        val successResult = AiTrendAnalysisResult(
            trendSummary = "Cramps and mood tended to rise together on day 1 of your logged periods.",
            keyPatterns = listOf(
                "Cramps (7/10) and Mood (6/10) overlapped on $p2Start.",
                "Hydration reached 1500 ml with 5,200 walking steps logged today.",
            ),
            lifestyleRecommendations = listOf(
                LifestyleRecommendation(
                    title = "Top up hydration early",
                    category = "Nutrition & Hydration",
                    recommendation = "Add one extra glass of water mid-morning on heavy flow days.",
                    rationale = "Supports your current 1,500 ml intake toward your 2,000 ml goal.",
                ),
                LifestyleRecommendation(
                    title = "10-minute gentle walk",
                    category = "Movement",
                    recommendation = "Take a short low-impact walk when cramps begin.",
                    rationale = "Builds nicely on your 5,200-step baseline.",
                ),
            ),
            focusForNextCycle = "Wind down with warm tea and light stretching two days before your predicted window.",
            safetyNote = "Informational wellness guidance only — not medical advice.",
        )

        val fakeClient = object : CycleInsightsAiClient {
            override suspend fun analyzeTrends(digest: CycleAnalyticsDigest): AiTrendAnalysisResult {
                attempt++
                if (attempt == 1) {
                    throw IllegalStateException("Network unavailable while contacting Gemini")
                }
                return gate?.await() ?: successResult
            }
        }

        val viewModel = CycleCareViewModel(repository = repository, aiClient = fakeClient)

        composeRule.setContent {
            val uiState by viewModel.uiState.collectAsState()
            CycleCareTheme {
                if (!uiState.isLoading) {
                    InsightsScreen(
                        uiState = uiState,
                        onSelectTrendCategory = viewModel::selectTrendCategory,
                        onSelectTrendCompareCategory = viewModel::selectTrendCompareCategory,
                        onSelectTrendComparisonPair = viewModel::selectTrendComparisonPair,
                        onToggleAiInsightsEnabled = viewModel::setAiInsightsEnabled,
                        onAnalyzeWithGemini = viewModel::generateAiInsights,
                    )
                }
            }
        }

        waitForCondition { !viewModel.uiState.value.isLoading && viewModel.uiState.value.periods.size == 2 }

        // First click fails transparently (no silent mock fallback)
        composeRule.onNodeWithTag("ai_insights_generate_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()

        waitForCondition { viewModel.uiState.value.aiInsightsState is AiInsightsUiState.Error }
        composeRule.onNodeWithTag("ai_insights_error_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("ai_insights_error_message")
            .performScrollTo()
            .assertTextContains("Network unavailable while contacting Gemini", substring = true)

        // Prepare gated second attempt to verify Loading state -> Success transition
        val retryGate = CompletableDeferred<AiTrendAnalysisResult>()
        gate = retryGate
        composeRule.onNodeWithTag("ai_insights_retry_button")
            .performScrollTo()
            .performClick()

        waitForCondition { viewModel.uiState.value.aiInsightsState is AiInsightsUiState.Loading }
        composeRule.onNodeWithTag("ai_insights_loading").performScrollTo().assertIsDisplayed()

        retryGate.complete(successResult)
        waitForCondition { viewModel.uiState.value.aiInsightsState is AiInsightsUiState.Success }

        composeRule.onNodeWithTag("ai_insights_summary")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Cramps and mood tended to rise together", substring = true)
        composeRule.onNodeWithTag("ai_insights_patterns")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("ai_insights_recommendations")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("ai_recommendation_item_0")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Top up hydration early", substring = true)
        composeRule.onNodeWithTag("ai_recommendation_item_1")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("10-minute gentle walk", substring = true)
        composeRule.onNodeWithTag("ai_insights_next_focus")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Wind down with warm tea", substring = true)
        composeRule.onNodeWithTag("ai_insights_refresh_button")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
