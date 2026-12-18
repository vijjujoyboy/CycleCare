package com.example.features.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.application.CycleCareUiState
import com.example.domain.model.RemedyFeedbackOption
import com.example.domain.model.SamplePreviewData
import com.example.domain.model.SmokingStatus
import com.example.domain.model.SymptomCategory
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.LocalStorageBanner
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CycleCareThemeExtras

@Composable
fun InsightsScreen(
    uiState: CycleCareUiState,
    onSelectTrendCategory: (SymptomCategory?) -> Unit = {},
    onSelectTrendCompareCategory: (SymptomCategory?) -> Unit = {},
    onSelectTrendComparisonPair: (SymptomCategory, SymptomCategory) -> Unit = { _, _ -> },
    onOpenSymptomSheet: () -> Unit = {},
    onToggleAiInsightsEnabled: (Boolean) -> Unit = {},
    onAnalyzeWithGemini: () -> Unit = {},
    onAcknowledgePatternAlert: (ruleId: String, fingerprint: String) -> Unit = { _, _ -> },
    onRestorePatternAlerts: () -> Unit = {},
    onOpenExport: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onOpenPhaseJournal: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val summary = uiState.cycleSummary
    val hasLoggedData = uiState.periods.isNotEmpty() ||
        uiState.symptoms.isNotEmpty() ||
        uiState.painLogs.isNotEmpty() ||
        uiState.remedySessions.isNotEmpty() ||
        uiState.phaseJournalEntries.isNotEmpty() ||
        uiState.dailyCheckIns.isNotEmpty() ||
        uiState.dailyHabitLogs.any {
            it.waterMl > 0 || it.walkingSteps > 0 || it.runningMinutes > 0 ||
                it.stretchingMinutes > 0 || it.junkFoodCount > 0 || it.highSugarCount > 0 ||
                it.caffeineCount > 0 || (uiState.smokingStatus != SmokingStatus.NON_SMOKER && it.smokingCount > 0) ||
                it.herbalTeaCount > 0 || it.balancedMealsCount > 0
        }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 20.dp),
    ) {
        ResponsiveScreenContainer {
            Text(
                text = stringResource(R.string.insights_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.insights_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))
            LocalStorageBanner()
            Spacer(modifier = Modifier.height(16.dp))

            if (uiState.periods.isEmpty() && uiState.symptoms.isEmpty() && uiState.remedySessions.isEmpty()) {
                SymptomPatternAlertsSection(
                    activeAlerts = uiState.activePatternAlerts,
                    dismissedAlerts = uiState.dismissedPatternAlerts,
                    patternAlertsEnabled = uiState.patternAlertsEnabled,
                    onAcknowledgeAlert = onAcknowledgePatternAlert,
                    onRestoreDismissed = onRestorePatternAlerts,
                    onExportForDoctor = onOpenExport,
                    onManageNotifications = onOpenReminders,
                )
                Spacer(modifier = Modifier.height(14.dp))
                SymptomTrendsChartCard(
                    trends = uiState.symptomTrends,
                    onSelectCategory = onSelectTrendCategory,
                    onSelectCompareCategory = onSelectTrendCompareCategory,
                    onSelectComparisonPair = onSelectTrendComparisonPair,
                    onLogSymptomsClick = onOpenSymptomSheet,
                )
                Spacer(modifier = Modifier.height(14.dp))
                AiInsightsSection(
                    aiState = uiState.aiInsightsState,
                    hasLoggedData = hasLoggedData,
                    aiInsightsEnabled = uiState.aiInsightsEnabled,
                    onToggleAiInsights = onToggleAiInsightsEnabled,
                    onAnalyzeClick = onAnalyzeWithGemini,
                    phaseJournalCount = uiState.phaseJournalEntries.size,
                    onOpenPhaseJournal = onOpenPhaseJournal,
                )
                Spacer(modifier = Modifier.height(14.dp))
                CalmSectionCard {
                    Text(
                        text = stringResource(R.string.insights_not_enough_data),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    InsightMetricCard(
                        label = stringResource(R.string.insights_avg_cycle),
                        value = summary.averageCycleLengthDays?.let { "$it days" } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    InsightMetricCard(
                        label = stringResource(R.string.insights_avg_period),
                        value = summary.averagePeriodDurationDays?.let { "$it days" } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val rangeText = if (summary.minCycleLengthDays != null && summary.maxCycleLengthDays != null) {
                        "${summary.minCycleLengthDays} – ${summary.maxCycleLengthDays} days"
                    } else "—"
                    InsightMetricCard(
                        label = stringResource(R.string.insights_variability),
                        value = rangeText,
                        modifier = Modifier.weight(1f),
                    )
                    InsightMetricCard(
                        label = stringResource(R.string.insights_valid_cycles),
                        value = "${summary.validCyclesCount} cycles",
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                SymptomPatternAlertsSection(
                    activeAlerts = uiState.activePatternAlerts,
                    dismissedAlerts = uiState.dismissedPatternAlerts,
                    patternAlertsEnabled = uiState.patternAlertsEnabled,
                    onAcknowledgeAlert = onAcknowledgePatternAlert,
                    onRestoreDismissed = onRestorePatternAlerts,
                    onExportForDoctor = onOpenExport,
                    onManageNotifications = onOpenReminders,
                )

                Spacer(modifier = Modifier.height(18.dp))

                SymptomTrendsChartCard(
                    trends = uiState.symptomTrends,
                    onSelectCategory = onSelectTrendCategory,
                    onSelectCompareCategory = onSelectTrendCompareCategory,
                    onSelectComparisonPair = onSelectTrendComparisonPair,
                    onLogSymptomsClick = onOpenSymptomSheet,
                )

                Spacer(modifier = Modifier.height(18.dp))

                AiInsightsSection(
                    aiState = uiState.aiInsightsState,
                    hasLoggedData = hasLoggedData,
                    aiInsightsEnabled = uiState.aiInsightsEnabled,
                    onToggleAiInsights = onToggleAiInsightsEnabled,
                    onAnalyzeClick = onAnalyzeWithGemini,
                    phaseJournalCount = uiState.phaseJournalEntries.size,
                    onOpenPhaseJournal = onOpenPhaseJournal,
                )

                Spacer(modifier = Modifier.height(18.dp))

                SectionHeader(title = stringResource(R.string.insights_recent_cycles_title))
                Spacer(modifier = Modifier.height(10.dp))

                CalmSectionCard {
                    if (summary.recentCycleBars.isEmpty()) {
                        Text(
                            text = stringResource(R.string.insights_not_enough_data),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        summary.recentCycleBars.forEach { (label, days) ->
                            val fraction = (days.toFloat() / 40f).coerceIn(0.2f, 1f)
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(label, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "$days days",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                SectionHeader(title = stringResource(R.string.insights_symptom_summary_title))
                Spacer(modifier = Modifier.height(10.dp))

                CalmSectionCard {
                    if (uiState.symptoms.isEmpty() && uiState.remedySessions.isEmpty()) {
                        Text(
                            text = stringResource(R.string.calendar_no_entries),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val recentSymptoms = uiState.symptoms.take(5)
                        recentSymptoms.forEachIndexed { idx, sym ->
                            val label = runCatching { SymptomCategory.valueOf(sym.symptomCode).label }
                                .getOrDefault(sym.symptomCode)
                            Text(
                                text = "You recorded $label on ${sym.date}${sym.severity?.let { " (intensity $it/10)" } ?: ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(vertical = 6.dp),
                            )
                            if (idx < recentSymptoms.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }

                        if (uiState.remedySessions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            uiState.remedySessions.take(3).forEach { remedy ->
                                val title = SamplePreviewData.comfortMeasures
                                    .firstOrNull { it.id == remedy.remedyCode }?.title ?: remedy.remedyCode
                                val feedbackLabel = runCatching {
                                    RemedyFeedbackOption.valueOf(remedy.feedback).label
                                }.getOrDefault(remedy.feedback)
                                Text(
                                    text = "${remedy.date} · You reported pain ${remedy.painBefore}/10 before and ${remedy.painAfter}/10 after $title ($feedbackLabel).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.wellnessTeal,
                                    modifier = Modifier.padding(vertical = 3.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.insights_non_causal_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    CalmSectionCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
