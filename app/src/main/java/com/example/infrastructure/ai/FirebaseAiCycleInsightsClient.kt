package com.example.infrastructure.ai

import android.util.Log
import com.example.domain.AiInsightsJsonParser
import com.example.domain.AiTrendAnalysisResult
import com.example.domain.CycleAnalyticsDigest
import com.example.domain.PhaseJournalSentimentDigest
import com.example.domain.PhaseJournalSentimentJsonParser
import com.example.domain.PhaseJournalSentimentResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

interface CycleInsightsAiClient {
    suspend fun analyzeTrends(digest: CycleAnalyticsDigest): AiTrendAnalysisResult

    suspend fun analyzePhaseJournalSentiment(
        digest: PhaseJournalSentimentDigest,
    ): PhaseJournalSentimentResult {
        throw UnsupportedOperationException("Phase journal sentiment analysis is not implemented on this client.")
    }
}

class FirebaseAiCycleInsightsClient : CycleInsightsAiClient {

    private val lifestyleRecommendationSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short actionable title for the lifestyle tip"),
            "category" to Schema.enumeration(
                values = listOf(
                    "Movement",
                    "Nutrition & Hydration",
                    "Rest & Recovery",
                    "Symptom Comfort",
                    "Tracking Habit",
                ),
                description = "Category of the lifestyle recommendation",
            ),
            "recommendation" to Schema.string(
                description = "Personalized, supportive lifestyle suggestion tailored to the user's logged patterns",
            ),
            "rationale" to Schema.string(
                description = "How this relates to the user's recorded symptom trends, cycle phase, or daily habits",
            ),
        ),
    )

    private val insightsResponseSchema = Schema.obj(
        properties = mapOf(
            "trendSummary" to Schema.string(
                description = "2 to 3 sentence synthesis of the user's 3-month symptom trends, cycle phases, and habit data",
            ),
            "keyPatterns" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concise observations grounded in the provided counts and dates",
            ),
            "lifestyleRecommendations" to Schema.array(
                items = lifestyleRecommendationSchema,
                description = "3 to 4 practical, gentle lifestyle recommendations tailored to the logged data",
            ),
            "focusForNextCycle" to Schema.string(
                description = "One supportive preparation tip for the upcoming cycle phase or predicted period window",
            ),
            "safetyNote" to Schema.string(
                description = "Brief reminder that guidance is informational and not medical diagnosis or dosage advice",
            ),
        ),
    )

    private val entrySentimentFlagSchema = Schema.obj(
        properties = mapOf(
            "entryId" to Schema.string(description = "Exact entryId from the prompt"),
            "date" to Schema.string(description = "ISO date YYYY-MM-DD of the reflection"),
            "phaseLabel" to Schema.string(description = "Cycle phase label for the reflection"),
            "polarity" to Schema.enumeration(
                values = listOf("POSITIVE", "NEGATIVE", "MIXED", "NEUTRAL"),
                description = "Sentiment polarity detected in this reflection note",
            ),
            "keyCue" to Schema.string(description = "Brief 3 to 7 word emotional or contextual cue from the note"),
        ),
    )

    private val sentimentResponseSchema = Schema.obj(
        properties = mapOf(
            "overallPolarity" to Schema.enumeration(
                values = listOf("POSITIVE", "NEGATIVE", "MIXED", "NEUTRAL"),
                description = "Overall sentiment trend across the user's reflections",
            ),
            "trendDirection" to Schema.enumeration(
                values = listOf("IMPROVING", "WORSENING", "STABLE", "FLUCTUATING"),
                description = "Direction of sentiment across chronological dates from oldest to newest",
            ),
            "trendHeadline" to Schema.string(
                description = "Short 4 to 8 word summary flagging the overall positive or negative sentiment trend",
            ),
            "trendSummary" to Schema.string(
                description = "2 to 3 sentence overview of how emotional tone and strain shifted across dates and cycle phases",
            ),
            "positiveFlags" to Schema.array(
                items = Schema.string(),
                description = "Positive sentiment shifts, resilience moments, or uplifting themes grounded in the notes",
            ),
            "negativeFlags" to Schema.array(
                items = Schema.string(),
                description = "Negative sentiment shifts, overwhelm, stress, or low-mood patterns grounded in the notes",
            ),
            "entryFlags" to Schema.array(
                items = entrySentimentFlagSchema,
                description = "Sentiment flag for each provided entryId",
            ),
            "supportiveSuggestion" to Schema.string(
                description = "One gentle, non-judgmental self-care or reflection suggestion tied to the trend",
            ),
            "safetyNote" to Schema.string(
                description = "Brief reminder that sentiment analysis reflects personal journal patterns only and is not clinical care or diagnosis",
            ),
        ),
    )

    private val insightsSystemInstruction: Content by lazy {
        content {
            text(
                """
                You are a calm, supportive menstrual wellness and lifestyle insights assistant inside CycleCare.
                Rules:
                - Ground every observation and recommendation in the user's actual logged metrics provided in the prompt.
                - When Phase Journal reflections are provided, use the user's personal emotional, sleep, stress, or routine notes within each cycle phase to interpret why mood and symptom logs may have shifted.
                - Do NOT diagnose PCOS, PCOD, endometriosis, or any medical condition.
                - Do NOT recommend medication dosages, prescriptions, or starting/stopping medications.
                - Do NOT claim contraception efficacy or "safe days".
                - Keep lifestyle suggestions practical, encouraging, and non-judgmental (hydration, walking/gentle movement, balanced meals, rest, heat/comfort tools, symptom logging).
                """.trimIndent(),
            )
        }
    }

    private val sentimentSystemInstruction: Content by lazy {
        content {
            text(
                """
                You are an empathetic sentiment trend analyzer for a private menstrual wellness journal inside CycleCare.
                Rules:
                - Evaluate chronological Phase Journal notes from oldest to newest and accurately flag positive sentiment trends, negative or emotional strain trends, or mixed shifts across cycle phases.
                - Ground every flag, cue, and summary strictly in what the user actually wrote.
                - Preserve each note's exact entryId in entryFlags.
                - Do NOT diagnose mental health disorders, depression, anxiety disorders, PMDD, or any medical condition.
                - Keep tone warm, validating, non-judgmental, and informational.
                """.trimIndent(),
            )
        }
    }

    private fun insightsGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = insightsResponseSchema
        temperature = 0.4f
        maxOutputTokens = STRUCTURED_MAX_OUTPUT_TOKENS
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun sentimentGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = sentimentResponseSchema
        temperature = 0.25f
        maxOutputTokens = STRUCTURED_MAX_OUTPUT_TOKENS
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryInsightsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = insightsGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = insightsSystemInstruction,
        )
    }

    private val fallbackInsightsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = insightsGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = insightsSystemInstruction,
        )
    }

    private val primarySentimentModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = sentimentGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = sentimentSystemInstruction,
        )
    }

    private val fallbackSentimentModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = sentimentGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sentimentSystemInstruction,
        )
    }

    private suspend fun streamStructuredJson(
        model: GenerativeModel,
        prompt: String,
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString()
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient failure; falling back to $FALLBACK_MODEL_NAME", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun analyzeTrends(digest: CycleAnalyticsDigest): AiTrendAnalysisResult {
        try {
            val rawJson = runWithFallback(
                primary = primaryInsightsModel,
                fallback = fallbackInsightsModel,
            ) { model ->
                streamStructuredJson(model, digest.promptText)
            }
            if (rawJson.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response.")
            }
            return AiInsightsJsonParser.parse(rawJson)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini trend analysis timed out after fallback attempt", e)
            throw IllegalStateException("Analysis timed out. Please try again.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI trend analysis failed", e)
            throw e
        }
    }

    override suspend fun analyzePhaseJournalSentiment(
        digest: PhaseJournalSentimentDigest,
    ): PhaseJournalSentimentResult {
        try {
            val rawJson = runWithFallback(
                primary = primarySentimentModel,
                fallback = fallbackSentimentModel,
            ) { model ->
                streamStructuredJson(model, digest.promptText)
            }
            if (rawJson.isBlank()) {
                throw IllegalStateException("Gemini returned an empty sentiment response.")
            }
            return PhaseJournalSentimentJsonParser.parse(rawJson)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini phase journal sentiment analysis timed out after fallback attempt", e)
            throw IllegalStateException("Sentiment analysis timed out. Please try again.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI phase journal sentiment analysis failed", e)
            throw e
        }
    }

    companion object {
        private const val TAG = "FirebaseAiInsights"
        internal const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
        internal const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        internal const val PRIMARY_TIMEOUT_MS = 25_000L
        internal const val FALLBACK_TIMEOUT_MS = 35_000L
        internal const val STRUCTURED_MAX_OUTPUT_TOKENS = 4096

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
        )

        internal fun isTransientAiFailure(e: Throwable): Boolean {
            if (e is RequestTimeoutException || e is QuotaExceededException) {
                return true
            }
            if (e is ServerException) {
                val message = e.message.orEmpty().lowercase()
                if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                    return false
                }
                return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                    TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
            }
            return false
        }
    }
}
