package com.example.domain

import com.example.domain.model.CyclePhase
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.PhaseJournalTag
import com.example.infrastructure.database.PhaseJournalEntryEntity
import org.json.JSONObject

enum class SentimentPolarity(val label: String) {
    POSITIVE("Positive trend"),
    NEGATIVE("Negative / strain trend"),
    MIXED("Mixed trend"),
    NEUTRAL("Neutral / steady"),
}

enum class SentimentDirection(val label: String) {
    IMPROVING("Improving over time"),
    WORSENING("Increasing strain over time"),
    STABLE("Steady over time"),
    FLUCTUATING("Fluctuating across phases"),
}

data class EntrySentimentFlag(
    val entryId: String,
    val date: String,
    val phaseLabel: String,
    val polarity: SentimentPolarity,
    val keyCue: String,
)

data class PhaseJournalSentimentResult(
    val overallPolarity: SentimentPolarity,
    val trendDirection: SentimentDirection,
    val trendHeadline: String,
    val trendSummary: String,
    val positiveFlags: List<String>,
    val negativeFlags: List<String>,
    val entryFlags: List<EntrySentimentFlag>,
    val supportiveSuggestion: String,
    val safetyNote: String,
)

sealed interface PhaseJournalSentimentUiState {
    data object Idle : PhaseJournalSentimentUiState
    data object Loading : PhaseJournalSentimentUiState
    data class Success(
        val result: PhaseJournalSentimentResult,
        val generatedAtLabel: String,
    ) : PhaseJournalSentimentUiState

    data class Error(val message: String) : PhaseJournalSentimentUiState
}

data class PhaseJournalSentimentDigest(
    val entryCount: Int,
    val hasEntries: Boolean,
    val promptText: String,
)

object PhaseJournalSentimentPromptBuilder {

    fun buildDigest(
        entries: List<PhaseJournalEntryEntity>,
        cycleSummary: CycleSummaryMetrics,
        todayIso: String,
    ): PhaseJournalSentimentDigest {
        val ordered = entries
            .sortedWith(compareBy<PhaseJournalEntryEntity> { it.date }.thenBy { it.createdAt })
            .takeLast(25)

        val prompt = buildString {
            appendLine("Analyze the emotional sentiment and trend trajectory across this user's chronological Phase Journal reflections as of $todayIso.")
            appendLine("Identify overall sentiment polarity (POSITIVE, NEGATIVE, MIXED, or NEUTRAL), how sentiment changes over time (IMPROVING, WORSENING, STABLE, or FLUCTUATING), specific positive shifts or resilient themes (positiveFlags), specific negative, stress, overwhelm, or emotional strain themes (negativeFlags), and a sentiment flag for each entryId below.")
            appendLine()
            appendLine("## Cycle Context")
            appendLine("- Estimated current phase: ${cycleSummary.estimatedPhaseLabel ?: cycleSummary.currentPhase.label}")
            cycleSummary.currentCycleDay?.let { appendLine("- Current cycle day: Day $it") }
            appendLine("- Total reflections included (oldest to newest): ${ordered.size}")
            appendLine()
            appendLine("## Chronological Phase Journal Reflections (Oldest -> Newest)")
            ordered.forEach { entry ->
                val phaseLabel = runCatching { CyclePhase.valueOf(entry.phase).label }
                    .getOrDefault(entry.phase)
                val dayPart = entry.cycleDay?.let { " | Cycle Day $it" }.orEmpty()
                val tagPart = entry.contextTag?.let { code ->
                    val lbl = runCatching { PhaseJournalTag.valueOf(code).label }.getOrDefault(code)
                    " | context=$lbl"
                }.orEmpty()
                val moodPart = entry.moodContext?.let { code ->
                    val lbl = runCatching { DailyMoodOption.valueOf(code).label }.getOrDefault(code)
                    " | mood=$lbl"
                }.orEmpty()
                val titlePart = entry.title?.takeIf { it.isNotBlank() }?.let { " | title=\"$it\"" }.orEmpty()
                val cleanNote = entry.reflectionText.replace("\n", " ").trim()
                appendLine("- entryId=${entry.id} | date=${entry.date} | phase=$phaseLabel$dayPart$tagPart$moodPart$titlePart | note=\"$cleanNote\"")
            }
        }

        return PhaseJournalSentimentDigest(
            entryCount = ordered.size,
            hasEntries = ordered.isNotEmpty(),
            promptText = prompt,
        )
    }
}

object PhaseJournalSentimentJsonParser {

    fun parse(jsonText: String): PhaseJournalSentimentResult {
        val json = JSONObject(jsonText)
        val overallPolarity = parsePolarity(json.optString("overallPolarity"))
        val trendDirection = parseDirection(json.optString("trendDirection"))
        val trendHeadline = json.optString("trendHeadline").trim()
        val trendSummary = json.optString("trendSummary").trim()

        require(trendHeadline.isNotEmpty() && trendSummary.isNotEmpty()) {
            "Gemini sentiment response was missing required trend fields."
        }

        val positiveFlags = parseStringArray(json.optJSONArray("positiveFlags"))
        val negativeFlags = parseStringArray(json.optJSONArray("negativeFlags"))

        val entryFlagsArray = json.optJSONArray("entryFlags")
        val entryFlags = buildList {
            if (entryFlagsArray != null) {
                for (i in 0 until entryFlagsArray.length()) {
                    val obj = entryFlagsArray.optJSONObject(i) ?: continue
                    val entryId = obj.optString("entryId").trim()
                    if (entryId.isEmpty()) continue
                    add(
                        EntrySentimentFlag(
                            entryId = entryId,
                            date = obj.optString("date").trim(),
                            phaseLabel = obj.optString("phaseLabel").trim(),
                            polarity = parsePolarity(obj.optString("polarity")),
                            keyCue = obj.optString("keyCue").trim(),
                        ),
                    )
                }
            }
        }

        val supportiveSuggestion = json.optString("supportiveSuggestion").trim()
        val safetyNote = json.optString("safetyNote").trim().ifEmpty {
            "Sentiment trends reflect patterns in your personal notes only and are not a mental health or medical diagnosis."
        }

        return PhaseJournalSentimentResult(
            overallPolarity = overallPolarity,
            trendDirection = trendDirection,
            trendHeadline = trendHeadline,
            trendSummary = trendSummary,
            positiveFlags = positiveFlags,
            negativeFlags = negativeFlags,
            entryFlags = entryFlags,
            supportiveSuggestion = supportiveSuggestion,
            safetyNote = safetyNote,
        )
    }

    private fun parseStringArray(array: org.json.JSONArray?): List<String> = buildList {
        if (array != null) {
            for (i in 0 until array.length()) {
                val item = array.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    private fun parsePolarity(raw: String): SentimentPolarity = when (raw.trim().uppercase()) {
        "POSITIVE" -> SentimentPolarity.POSITIVE
        "NEGATIVE" -> SentimentPolarity.NEGATIVE
        "MIXED" -> SentimentPolarity.MIXED
        else -> SentimentPolarity.NEUTRAL
    }

    private fun parseDirection(raw: String): SentimentDirection = when (raw.trim().uppercase()) {
        "IMPROVING" -> SentimentDirection.IMPROVING
        "WORSENING" -> SentimentDirection.WORSENING
        "FLUCTUATING" -> SentimentDirection.FLUCTUATING
        else -> SentimentDirection.STABLE
    }
}
