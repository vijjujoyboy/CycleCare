package com.example.features.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.MonthlyTrendsDashboardSummary
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras
import java.util.Locale

@Composable
fun MonthlyTrendsDashboardCard(
    trends: MonthlyTrendsDashboardSummary,
    onOpenInsights: () -> Unit,
    onLogSymptoms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors

    CalmSectionCard(
        modifier = modifier.testTag("home_monthly_trends_card"),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Insights,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_monthly_trends_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (trends.monthLabel.isNotBlank()) {
                            StatusPillBadge(
                                text = trends.monthLabel,
                                containerColor = extended.lavenderCard,
                                contentColor = extended.onLavenderCard,
                                icon = null,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.home_monthly_trends_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            TextButton(
                onClick = onOpenInsights,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_monthly_trends_open_insights"),
            ) {
                Text(
                    text = stringResource(R.string.home_monthly_trends_full_cta),
                    style = MaterialTheme.typography.labelLarge,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // KPI metrics row: Average cycle length, Monthly symptom days, Monthly average intensity
        val avgCycleValue = when {
            trends.averageCycleLengthDays != null -> "${trends.averageCycleLengthDays}d"
            trends.typicalCycleLengthFallback != null -> "~${trends.typicalCycleLengthFallback}d"
            else -> "—"
        }
        val avgCycleCaption = when {
            trends.averageCycleLengthDays != null && trends.minCycleLengthDays != null &&
                trends.maxCycleLengthDays != null && trends.validCyclesCount > 1 ->
                "${trends.minCycleLengthDays}–${trends.maxCycleLengthDays}d range"
            trends.averageCycleLengthDays != null && trends.validCyclesCount == 1 ->
                stringResource(R.string.home_monthly_trends_cycle_one)
            trends.averageCycleLengthDays != null ->
                stringResource(R.string.home_monthly_trends_cycle_count, trends.validCyclesCount)
            trends.typicalCycleLengthFallback != null ->
                stringResource(R.string.home_monthly_trends_cycle_baseline)
            else ->
                stringResource(R.string.home_monthly_trends_cycle_needed)
        }

        val symptomDaysValue = "${trends.loggedSymptomDaysThisMonth}d"
        val symptomDaysCaption = when {
            trends.previousMonthSymptomDays > 0 -> {
                val delta = trends.loggedSymptomDaysThisMonth - trends.previousMonthSymptomDays
                val prefix = if (delta >= 0) "+" else ""
                "$prefix${delta}d vs prev mo"
            }
            trends.averagePeriodDurationDays != null ->
                "Period avg ${trends.averagePeriodDurationDays}d"
            else ->
                "${trends.totalSymptomEntriesThisMonth} entries"
        }

        val avgIntensityValue = trends.averageDiscomfortThisMonth?.let {
            String.format(Locale.US, "%.1f/10", it)
        } ?: "—"
        val avgIntensityCaption = if (trends.averagePeriodDurationDays != null) {
            "Period avg ${trends.averagePeriodDurationDays}d"
        } else {
            trends.scopeLabel.ifBlank { trends.monthLabel }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MonthlyMetricTile(
                label = stringResource(R.string.home_monthly_trends_avg_cycle_label),
                value = avgCycleValue,
                caption = avgCycleCaption,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                valueColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_monthly_trends_avg_cycle"),
            )
            MonthlyMetricTile(
                label = stringResource(R.string.home_monthly_trends_symptom_days_label),
                value = symptomDaysValue,
                caption = symptomDaysCaption,
                containerColor = extended.lavenderCard.copy(alpha = 0.72f),
                valueColor = extended.onLavenderCard,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_monthly_trends_symptom_days"),
            )
            MonthlyMetricTile(
                label = stringResource(R.string.home_monthly_trends_avg_intensity_label),
                value = avgIntensityValue,
                caption = avgIntensityCaption,
                containerColor = extended.wellnessContainer.copy(alpha = 0.72f),
                valueColor = extended.wellnessTeal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_monthly_trends_avg_intensity"),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        if (trends.topRecurringSymptoms.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_monthly_trends_empty_state"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_monthly_trends_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = onLogSymptoms,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("home_monthly_trends_log_cta"),
                    ) {
                        Text(stringResource(R.string.home_monthly_trends_log_cta))
                    }
                }
            }
        } else {
            Text(
                text = stringResource(
                    R.string.home_monthly_trends_recurring_heading,
                    trends.scopeLabel.ifBlank { trends.monthLabel },
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))

            val barColors = listOf(
                MaterialTheme.colorScheme.primary,
                extended.wellnessTeal,
                MaterialTheme.colorScheme.secondary,
                extended.periodMarker,
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                trends.topRecurringSymptoms.forEachIndexed { idx, stat ->
                    val barColor = barColors[idx % barColors.size]
                    val intensitySuffix = stat.averageIntensity?.let {
                        String.format(Locale.US, " · avg %.1f/10", it)
                    } ?: ""
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {}
                            .testTag("home_monthly_trend_symptom_${stat.category.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stat.category.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${stat.loggedDays}d$intensitySuffix",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { stat.shareOfMax },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(MaterialTheme.shapes.small),
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round,
                        )
                    }
                }
            }

            trends.topMoodThisMonth?.let { moodSummary ->
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extended.lavenderCard.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .testTag("home_monthly_trends_top_mood"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mood,
                            contentDescription = null,
                            tint = extended.onLavenderCard,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(
                                R.string.home_monthly_trends_top_mood,
                                trends.monthLabel,
                                moodSummary.mood.label,
                                moodSummary.loggedDays,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = extended.onLavenderCard,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyMetricTile(
    label: String,
    value: String,
    caption: String,
    containerColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
