package com.example.domain

import com.example.domain.model.CyclePhase
import com.example.domain.model.CycleRegularity
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.PhaseJournalTag
import com.example.domain.model.RemedyFeedbackOption
import com.example.domain.model.SamplePreviewData
import com.example.domain.model.SmokingStatus
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.DailyHabitLogEntity
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.infrastructure.database.MedicationReminderEntity
import com.example.infrastructure.database.PainLogEntity
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.infrastructure.database.PhaseJournalEntryEntity
import com.example.infrastructure.database.RemedySessionEntity
import com.example.infrastructure.database.SymptomLogEntity
import org.json.JSONObject
import java.util.Locale

data class LifestyleRecommendation(
    val title: String,
    val category: String,
    val recommendation: String,
    val rationale: String,
)

data class AiTrendAnalysisResult(
    val trendSummary: String,
    val keyPatterns: List<String>,
    val lifestyleRecommendations: List<LifestyleRecommendation>,
    val focusForNextCycle: String,
    val safetyNote: String,
)

sealed interface AiInsightsUiState {
    data object Idle : AiInsightsUiState
    data object Loading : AiInsightsUiState
    data class Success(
        val analysis: AiTrendAnalysisResult,
        val generatedAtLabel: String,
    ) : AiInsightsUiState

    data class Error(val message: String) : AiInsightsUiState
}

data class CycleAnalyticsDigest(
    val hasSufficientData: Boolean,
    val regularity: CycleRegularity,
    val promptText: String,
)

object CycleInsightsPromptBuilder {

    fun buildDigest(
        periods: List<PeriodEntryEntity>,
        symptoms: List<SymptomLogEntity>,
        painLogs: List<PainLogEntity>,
        remedySessions: List<RemedySessionEntity>,
        dailyHabitLogs: List<DailyHabitLogEntity>,
        medicationReminders: List<MedicationReminderEntity>,
        cycleSummary: CycleSummaryMetrics,
        symptomTrends: ThreeMonthSymptomTrendsModel,
        todayIso: String,
        phaseJournalEntries: List<PhaseJournalEntryEntity> = emptyList(),
        dailyCheckIns: List<DailySymptomCheckInEntity> = emptyList(),
        smokingStatus: SmokingStatus = SmokingStatus.UNSPECIFIED,
    ): CycleAnalyticsDigest {
        val hasData = periods.isNotEmpty() ||
            symptoms.isNotEmpty() ||
            painLogs.isNotEmpty() ||
            remedySessions.isNotEmpty() ||
            phaseJournalEntries.isNotEmpty() ||
            dailyCheckIns.isNotEmpty() ||
            dailyHabitLogs.any {
                it.waterMl > 0 || it.walkingSteps > 0 || it.runningMinutes > 0 ||
                    it.stretchingMinutes > 0 || it.junkFoodCount > 0 || it.highSugarCount > 0 ||
                    it.caffeineCount > 0 || it.smokingCount > 0 || it.herbalTeaCount > 0 || it.balancedMealsCount > 0
            }

        val recentHabits = dailyHabitLogs
            .sortedByDescending { it.date }
            .take(14)

        val prompt = buildString {
            appendLine("Analyze this user's de-identified menstrual cycle, 3-month symptom trends, phase journal reflections, and daily lifestyle habit digest as of $todayIso.")
            appendLine("Use any Phase Journal reflections to interpret the emotional or life context behind mood and symptom logs, and generate empathetic, practical lifestyle recommendations strictly grounded in the recorded metrics below.")
            appendLine()
            appendLine("## Cycle & Prediction Summary")
            appendLine("- Self-reported pattern: ${cycleSummary.prediction.regularityProfile.label}")
            appendLine("- Recorded periods: ${periods.size}; valid cycle lengths used: ${cycleSummary.validCyclesCount}")
            cycleSummary.averageCycleLengthDays?.let { appendLine("- Average cycle length: $it days") }
            if (cycleSummary.minCycleLengthDays != null && cycleSummary.maxCycleLengthDays != null) {
                appendLine("- Cycle range: ${cycleSummary.minCycleLengthDays} to ${cycleSummary.maxCycleLengthDays} days")
            }
            cycleSummary.averagePeriodDurationDays?.let { appendLine("- Average period duration: $it days") }
            cycleSummary.currentCycleDay?.let { appendLine("- Current cycle day: Day $it") }
            cycleSummary.estimatedPhaseLabel?.let { appendLine("- Estimated current phase: $it") }
            cycleSummary.predictedNextPeriodStart?.let { start ->
                val daysStr = cycleSummary.daysUntilNextPeriod?.let { " ($it days from today)" }.orEmpty()
                appendLine("- Estimated next cycle start: $start$daysStr")
            }

            appendLine()
            appendLine("## 3-Month Symptom Trends (${symptomTrends.startIso} to ${symptomTrends.endIso})")
            appendLine("- Logged symptom days in last 3 months: ${symptomTrends.loggedSymptomDays} (${symptomTrends.totalSymptomLogs} entries in active filter)")
            appendLine("- Symptoms falling during logged period days: ${symptomTrends.periodWindowSymptomDays} day(s)")
            appendLine("- Symptoms falling 1–5 days pre-period: ${symptomTrends.prePeriodSymptomDays} day(s)")
            if (symptomTrends.topRecurringCategories.isNotEmpty()) {
                val topSummary = symptomTrends.topRecurringCategories.joinToString("; ") { (cat, days) ->
                    val catLogs = symptoms.filter { it.symptomCode == cat.name && it.severity != null }
                    val avg = if (catLogs.isNotEmpty()) {
                        String.format(Locale.US, " avg %.1f/10", catLogs.mapNotNull { it.severity }.average())
                    } else ""
                    "${cat.label}: ${days}d$avg"
                }
                appendLine("- Top recurring symptoms: $topSummary")
            }

            val crampsMoodTrends = if (symptomTrends.selectedCategory == SymptomCategory.CRAMPS &&
                symptomTrends.compareCategory == SymptomCategory.MOOD
            ) {
                symptomTrends
            } else {
                SymptomTrendCalculator.buildThreeMonthTrends(
                    periods = periods,
                    symptoms = symptoms,
                    todayIso = todayIso,
                    selectedCategory = SymptomCategory.CRAMPS,
                    compareCategory = SymptomCategory.MOOD,
                )
            }
            crampsMoodTrends.correlationInsight?.let { insight ->
                if (insight.primaryLoggedDays > 0 && insight.compareLoggedDays > 0) {
                    appendLine("- Cramps vs Mood overlap: ${insight.summaryText}")
                }
            }
            symptomTrends.correlationInsight?.let { activeInsight ->
                if (activeInsight.primaryCategory != SymptomCategory.CRAMPS ||
                    activeInsight.compareCategory != SymptomCategory.MOOD
                ) {
                    appendLine("- Active chart overlay (${activeInsight.primaryCategory.label} vs ${activeInsight.compareCategory.label}): ${activeInsight.summaryText}")
                }
            }

            if (symptoms.isNotEmpty()) {
                appendLine()
                appendLine("## Recent Symptom Entries (up to 10 most recent)")
                symptoms.take(10).forEach { s ->
                    val label = runCatching { SymptomCategory.valueOf(s.symptomCode).label }.getOrDefault(s.symptomCode)
                    val sev = s.severity?.let { " severity $it/10" }.orEmpty()
                    val notes = s.notes?.takeIf { it.isNotBlank() }?.let { " note=\"$it\"" }.orEmpty()
                    appendLine("- ${s.date}: $label$sev$notes")
                }
            }

            if (painLogs.isNotEmpty() || remedySessions.isNotEmpty()) {
                appendLine()
                appendLine("## Pain & Comfort Measure History")
                if (painLogs.isNotEmpty()) {
                    val avgPain = painLogs.map { it.intensity }.average()
                    appendLine(String.format(Locale.US, "- Pain assessments logged: %d (avg intensity %.1f/10)", painLogs.size, avgPain))
                }
                if (remedySessions.isNotEmpty()) {
                    val helpful = remedySessions.groupBy { it.remedyCode }.entries.joinToString("; ") { (code, list) ->
                        val title = SamplePreviewData.comfortMeasures.firstOrNull { it.id == code }?.title ?: code
                        val avgDrop = list.map { it.painBefore - it.painAfter }.average()
                        val latestFb = runCatching { RemedyFeedbackOption.valueOf(list.first().feedback).label }.getOrDefault(list.first().feedback)
                        String.format(Locale.US, "%s (%dx, avg pain change %+.1f, latest=%s)", title, list.size, -avgDrop, latestFb)
                    }
                    appendLine("- Comfort sessions: $helpful")
                }
            }

            if (recentHabits.isNotEmpty()) {
                appendLine()
                appendLine("## Hydration, Movement & Nutrition Habits (Last ${recentHabits.size} logged day(s))")
                val avgWater = recentHabits.map { it.waterMl }.average().toInt()
                val avgGoal = recentHabits.map { it.waterGoalMl }.average().toInt()
                val avgSteps = recentHabits.map { it.walkingSteps }.average().toInt()
                val totalRunMin = recentHabits.sumOf { it.runningMinutes }
                val totalStretchMin = recentHabits.sumOf { it.stretchingMinutes }
                val totalHerbalTea = recentHabits.sumOf { it.herbalTeaCount }
                val totalBalanced = recentHabits.sumOf { it.balancedMealsCount }
                val totalJunk = recentHabits.sumOf { it.junkFoodCount }
                val totalSugar = recentHabits.sumOf { it.highSugarCount }
                val totalCaffeine = recentHabits.sumOf { it.caffeineCount }
                val totalSmoking = recentHabits.sumOf { it.smokingCount }
                appendLine("- Avg daily hydration: $avgWater ml / $avgGoal ml target")
                appendLine("- Avg daily walking: $avgSteps steps; total running: $totalRunMin min; total gentle stretch: $totalStretchMin min")
                appendLine("- Supportive habits logged: $totalBalanced balanced meals, $totalHerbalTea herbal/warm teas")
                val smokingPart = if (smokingStatus != SmokingStatus.NON_SMOKER && totalSmoking > 0) {
                    ", $totalSmoking smoking log(s)"
                } else ""
                appendLine("- Potential trigger logs: $totalJunk junk food, $totalSugar high-sugar snacks, $totalCaffeine caffeinated drinks$smokingPart")
            }

            if (medicationReminders.isNotEmpty()) {
                val activeRoutineCount = medicationReminders.count { it.enabled }
                appendLine()
                appendLine("## Personal Routine Reminders")
                appendLine("- Active supplement/medication alerts configured: $activeRoutineCount of ${medicationReminders.size} (do NOT give dosage advice)")
            }

            if (dailyCheckIns.isNotEmpty()) {
                appendLine()
                appendLine("## Recent Daily Mood & Flow Check-ins (up to 10 most recent)")
                dailyCheckIns.sortedByDescending { it.date }.take(10).forEach { checkIn ->
                    val moodLabel = checkIn.mood?.let { code ->
                        runCatching { DailyMoodOption.valueOf(code).label }.getOrDefault(code)
                    } ?: "Not specified"
                    val flowLabel = runCatching { DailyFlowLevel.valueOf(checkIn.flowIntensity).label }
                        .getOrDefault(checkIn.flowIntensity)
                    val notes = checkIn.notes?.takeIf { it.isNotBlank() }?.let { " note=\"$it\"" }.orEmpty()
                    appendLine("- ${checkIn.date}: mood=$moodLabel, flow=$flowLabel, discomfort=${checkIn.discomfortLevel}/10$notes")
                }
            }

            if (phaseJournalEntries.isNotEmpty()) {
                appendLine()
                appendLine("## Phase Journal Reflections (Contextual Notes by Cycle Phase)")
                appendLine("- Use these personal reflections to interpret the emotional, stress, sleep, or lifestyle context of mood and symptom logs across phases:")
                phaseJournalEntries
                    .sortedWith(compareByDescending<PhaseJournalEntryEntity> { it.date }.thenByDescending { it.updatedAt })
                    .take(12)
                    .forEach { entry ->
                        val phaseLabel = runCatching { CyclePhase.valueOf(entry.phase).label }
                            .getOrDefault(entry.phase)
                        val dayPart = entry.cycleDay?.let { " · Cycle Day $it" }.orEmpty()
                        val tagPart = entry.contextTag?.let { code ->
                            val lbl = runCatching { PhaseJournalTag.valueOf(code).label }.getOrDefault(code)
                            " · context=$lbl"
                        }.orEmpty()
                        val moodPart = entry.moodContext?.let { code ->
                            val lbl = runCatching { DailyMoodOption.valueOf(code).label }.getOrDefault(code)
                            " · mood=$lbl"
                        }.orEmpty()
                        val titlePart = entry.title?.takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
                        val cleanNote = entry.reflectionText.replace("\n", " ").trim()
                        appendLine("- ${entry.date} ($phaseLabel$dayPart$tagPart$moodPart)$titlePart: \"$cleanNote\"")
                    }
            }
        }

        return CycleAnalyticsDigest(
            hasSufficientData = hasData,
            regularity = cycleSummary.prediction.regularityProfile,
            promptText = prompt,
        )
    }
}

object AiInsightsJsonParser {

    fun parse(jsonText: String): AiTrendAnalysisResult {
        val json = JSONObject(jsonText)
        val trendSummary = json.getString("trendSummary").trim()

        val patternsArray = json.optJSONArray("keyPatterns")
        val keyPatterns = buildList {
            if (patternsArray != null) {
                for (i in 0 until patternsArray.length()) {
                    val item = patternsArray.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }

        val recsArray = json.optJSONArray("lifestyleRecommendations")
        val recommendations = buildList {
            if (recsArray != null) {
                for (i in 0 until recsArray.length()) {
                    val obj = recsArray.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    val rec = obj.optString("recommendation").trim()
                    if (title.isNotEmpty() && rec.isNotEmpty()) {
                        add(
                            LifestyleRecommendation(
                                title = title,
                                category = obj.optString("category", "Lifestyle").trim().ifEmpty { "Lifestyle" },
                                recommendation = rec,
                                rationale = obj.optString("rationale").trim(),
                            ),
                        )
                    }
                }
            }
        }

        val focusForNextCycle = json.optString("focusForNextCycle").trim()
        val safetyNote = json.optString("safetyNote").trim().ifEmpty {
            "Informational lifestyle guidance only — not medical advice or diagnosis."
        }

        require(trendSummary.isNotEmpty()) { "AI response did not include a trend summary." }

        return AiTrendAnalysisResult(
            trendSummary = trendSummary,
            keyPatterns = keyPatterns,
            lifestyleRecommendations = recommendations,
            focusForNextCycle = focusForNextCycle,
            safetyNote = safetyNote,
        )
    }
}
