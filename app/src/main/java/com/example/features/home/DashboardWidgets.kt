package com.example.features.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.application.CycleCareUiState
import com.example.domain.CycleCalculator
import com.example.domain.model.CyclePhase
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.SymptomCategory
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleDayCircularProgressIndicator
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareExtendedColors
import com.example.ui.theme.CycleCareThemeExtras
import com.example.ui.theme.ThemePalette

/**
 * Resolves the active theme's phase-specific accent, container, and content colors
 * so the dashboard status pill, ring, and color planner match the selected theme.
 */
@Composable
internal fun rememberPhaseColorPair(
    phase: CyclePhase,
    extended: CycleCareExtendedColors = CycleCareThemeExtras.colors,
): Triple<Color, Color, Color> = when (phase) {
    CyclePhase.MENSTRUAL -> Triple(
        extended.periodMarker,
        extended.periodContainer,
        extended.onPeriodContainer,
    )
    CyclePhase.FOLLICULAR -> Triple(
        extended.follicularAccent,
        extended.follicularContainer,
        extended.onFollicularContainer,
    )
    CyclePhase.OVULATORY -> Triple(
        extended.wellnessTeal,
        extended.wellnessContainer,
        extended.onWellnessContainer,
    )
    CyclePhase.LUTEAL -> Triple(
        extended.lutealAccent,
        extended.lutealContainer,
        extended.onLutealContainer,
    )
    CyclePhase.GENERAL -> Triple(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.onSecondaryContainer,
    )
}

@Composable
internal fun HeroCycleDashboardCard(
    uiState: CycleCareUiState,
    todayIso: String,
    onLogSymptoms: () -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme
    val summary = uiState.cycleSummary
    val pred = summary.prediction

    val (_, phaseContainer, onPhaseContainer) = rememberPhaseColorPair(summary.currentPhase, extended)
    val heroGradient = Brush.linearGradient(
        colors = listOf(
            colorScheme.primaryContainer,
            extended.lutealContainer.copy(alpha = 0.85f),
            colorScheme.surface,
        ),
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_countdown_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = colorScheme.primaryContainer,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .background(heroGradient)
                .padding(20.dp),
        ) {
            val cycleDay = summary.currentCycleDay
            if (uiState.periods.isEmpty() || cycleDay == null) {
                Text(
                    text = stringResource(R.string.home_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colorScheme.onPrimaryContainer,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.home_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colorScheme.surface.copy(alpha = 0.86f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_countdown_empty_state"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.home_countdown_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurface,
                        )
                    }
                }
            } else {
                // Header: Current Cycle Day + Theme Phase Pill + Confidence/TFLite badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPillBadge(
                            text = summary.currentPhase.label,
                            containerColor = phaseContainer,
                            contentColor = onPhaseContainer,
                            icon = Icons.Outlined.Spa,
                            modifier = Modifier.testTag("home_current_phase_badge"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.home_cycle_day, cycleDay),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onPrimaryContainer,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = summary.estimatedPhaseLabel ?: "",
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusPillBadge(
                            text = pred.confidence.label,
                            containerColor = colorScheme.surface.copy(alpha = 0.9f),
                            contentColor = colorScheme.primary,
                            icon = null,
                        )
                        if (pred.mlBacked) {
                            StatusPillBadge(
                                text = stringResource(R.string.home_tflite_badge),
                                containerColor = colorScheme.secondaryContainer,
                                contentColor = colorScheme.onSecondaryContainer,
                                icon = Icons.Outlined.AutoAwesome,
                                modifier = Modifier.testTag("home_tflite_badge"),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Main Cycle Status Ring & Next Period Countdown Surface
                val predictedStart = summary.predictedNextPeriodStart
                val daysUntil = summary.daysUntilNextPeriod
                val cycleLen = (pred.predictedCycleLengthDays ?: 28).coerceAtLeast(1)
                val lastStartIso = summary.lastRecordedPeriodStart
                val fertileStartDay = if (lastStartIso != null && pred.fertileWindowStart != null) {
                    CycleCalculator.daysBetween(lastStartIso, pred.fertileWindowStart)?.plus(1)
                } else null
                val fertileEndDay = if (lastStartIso != null && pred.fertileWindowEnd != null) {
                    CycleCalculator.daysBetween(lastStartIso, pred.fertileWindowEnd)?.plus(1)
                } else null

                if (predictedStart != null && daysUntil != null) {
                    val countdownHeadline = when {
                        daysUntil <= 0 -> stringResource(R.string.home_countdown_due_today)
                        daysUntil == 1 -> stringResource(R.string.home_countdown_days_one)
                        else -> stringResource(R.string.home_countdown_days_many, daysUntil)
                    }
                    val countdownSubLabel = if (pred.isDelayedOrOverdue) {
                        stringResource(R.string.home_countdown_overdue_label)
                    } else {
                        stringResource(R.string.home_countdown_until_label)
                    }

                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = colorScheme.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        BoxWithConstraints(modifier = Modifier.padding(16.dp)) {
                            if (maxWidth >= 340.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    CycleDayCircularProgressIndicator(
                                        currentCycleDay = cycleDay,
                                        predictedCycleLengthDays = cycleLen,
                                        uncertaintyDays = pred.uncertaintyDays,
                                        expectedPeriodDurationDays = pred.expectedPeriodDurationDays,
                                        fertileWindowStartDay = fertileStartDay,
                                        fertileWindowEndDay = fertileEndDay,
                                        isDelayedOrOverdue = pred.isDelayedOrOverdue,
                                        ringSize = 140.dp,
                                        strokeWidth = 11.dp,
                                        showWindowLegend = false,
                                        progressTestTag = "home_countdown_progress",
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.home_countdown_title),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = countdownHeadline,
                                            style = MaterialTheme.typography.displaySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.primary,
                                            modifier = Modifier.testTag("home_countdown_value"),
                                        )
                                        Text(
                                            text = countdownSubLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = stringResource(R.string.home_countdown_estimated_start, predictedStart),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface,
                                            modifier = Modifier.testTag("home_countdown_date"),
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = countdownHeadline,
                                            style = MaterialTheme.typography.headlineLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.primary,
                                            modifier = Modifier.testTag("home_countdown_value"),
                                        )
                                        Text(
                                            text = countdownSubLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = stringResource(R.string.home_countdown_estimated_start, predictedStart),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface,
                                            modifier = Modifier.testTag("home_countdown_date"),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    CycleDayCircularProgressIndicator(
                                        currentCycleDay = cycleDay,
                                        predictedCycleLengthDays = cycleLen,
                                        uncertaintyDays = pred.uncertaintyDays,
                                        expectedPeriodDurationDays = pred.expectedPeriodDurationDays,
                                        fertileWindowStartDay = fertileStartDay,
                                        fertileWindowEndDay = fertileEndDay,
                                        isDelayedOrOverdue = pred.isDelayedOrOverdue,
                                        ringSize = 148.dp,
                                        strokeWidth = 11.dp,
                                        showWindowLegend = true,
                                        progressTestTag = "home_countdown_progress",
                                    )
                                }
                            }
                        }
                    }

                    // TFLite Upcoming Predictions Mini-Cards (1-tap jump to Calendar)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.home_hero_tflite_forecast_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PredictionPreviewTile(
                            label = stringResource(R.string.home_hero_next_period_label),
                            value = CycleCalculator.formatFriendlyShortDate(predictedStart),
                            accentColor = extended.periodMarker,
                            containerColor = extended.periodContainer,
                            onContainerColor = extended.onPeriodContainer,
                            onClick = onOpenCalendar,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_hero_next_period_tile"),
                        )
                        PredictionPreviewTile(
                            label = stringResource(R.string.home_hero_ovulation_label),
                            value = pred.estimatedOvulationDate?.let {
                                CycleCalculator.formatFriendlyShortDate(it)
                            } ?: "—",
                            accentColor = extended.wellnessTeal,
                            containerColor = extended.wellnessContainer,
                            onContainerColor = extended.onWellnessContainer,
                            onClick = onOpenCalendar,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_hero_ovulation_tile"),
                        )
                        val fertileSpan = if (pred.fertileWindowStart != null && pred.fertileWindowEnd != null) {
                            CycleCalculator.formatFriendlyDateRange(
                                startIso = pred.fertileWindowStart,
                                endIso = pred.fertileWindowEnd,
                            )
                        } else {
                            "—"
                        }
                        PredictionPreviewTile(
                            label = stringResource(R.string.home_hero_fertile_label),
                            value = fertileSpan,
                            accentColor = extended.follicularAccent,
                            containerColor = extended.follicularContainer,
                            onContainerColor = extended.onFollicularContainer,
                            onClick = onOpenCalendar,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_hero_fertile_tile"),
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.insights_not_enough_data),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onPrimaryContainer,
                    )
                }

                if (pred.predictedPeriodEarliest != null && pred.predictedPeriodLatest != null) {
                    val friendlyRange = CycleCalculator.formatFriendlyDateRange(
                        startIso = pred.predictedPeriodEarliest,
                        endIso = pred.predictedPeriodLatest,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(
                            R.string.home_expected_range,
                            friendlyRange,
                            pred.regularityProfile.label,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                        modifier = Modifier.testTag("home_expected_range_text"),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${stringResource(R.string.home_prediction_disclaimer)} · ${pred.explanationSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }

            // Today's live check-in status pill (1 click opens symptom sheet)
            Spacer(modifier = Modifier.height(12.dp))
            val todayCheckIn = uiState.dailyCheckIns.firstOrNull { it.date == todayIso }
            val todaySymptoms = uiState.symptoms.filter { it.date == todayIso }
            val todayStatusText = buildTodayStatusSummary(
                todayCheckInFlow = todayCheckIn?.flowIntensity,
                todayMood = todayCheckIn?.mood,
                todayEnergy = todayCheckIn?.energyLevel,
                todaySymptomCodes = todaySymptoms.map { it.symptomCode }.distinct(),
            )
            Surface(
                onClick = onLogSymptoms,
                shape = MaterialTheme.shapes.medium,
                color = colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("home_hero_today_status"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (todayStatusText != null) {
                            stringResource(R.string.home_hero_today_checkin_summary, todayStatusText)
                        } else {
                            stringResource(R.string.home_hero_today_checkin_empty)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PredictionPreviewTile(
    label: String,
    value: String,
    accentColor: Color,
    containerColor: Color,
    onContainerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 68.dp),
        shape = MaterialTheme.shapes.medium,
        color = containerColor.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = onContainerColor.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = onContainerColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickLogAndFeaturesDock(
    uiState: CycleCareUiState,
    todayIso: String,
    onLogPeriod: () -> Unit,
    onLogSymptoms: () -> Unit,
    onQuickToggleTodaySymptom: (SymptomCategory) -> Unit,
    onOpenPainRelief: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenPhaseJournal: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenLifeStageCare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme
    val quickCategories = listOf(
        SymptomCategory.CRAMPS,
        SymptomCategory.FATIGUE,
        SymptomCategory.HEADACHE,
        SymptomCategory.BLOATING,
        SymptomCategory.MOOD,
        SymptomCategory.BACK_PAIN,
    )

    val todayCheckInTags = uiState.dailyCheckIns
        .firstOrNull { it.date == todayIso }
        ?.discomfortTagsCsv
        .orEmpty()
        .split(",")
        .mapNotNull { token ->
            val trimmed = token.trim()
            if (trimmed.isEmpty()) null else runCatching { SymptomCategory.valueOf(trimmed) }.getOrNull()
        }
        .toSet()

    val loggedTodayCodes = uiState.symptoms
        .filter { it.date == todayIso }
        .mapNotNull { runCatching { SymptomCategory.valueOf(it.symptomCode) }.getOrNull() }
        .toSet() + todayCheckInTags

    Column(modifier = modifier.fillMaxWidth()) {
        // Primary 1-Click Action Buttons: Log Period + Quick-Log Daily Symptoms
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onLogPeriod,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 54.dp)
                    .testTag("home_log_period_button"),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colorScheme.primary),
            ) {
                Icon(
                    imageVector = Icons.Outlined.WaterDrop,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.home_action_log_period),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            FilledTonalButton(
                onClick = onLogSymptoms,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 54.dp)
                    .testTag("home_log_symptoms_button"),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = extended.wellnessContainer,
                    contentColor = extended.onWellnessContainer,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.home_action_log_symptoms),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 1-Tap Daily Symptom Quick-Toggle Strip (zero extra screens needed)
        CalmSectionCard(
            containerColor = colorScheme.surface,
            modifier = Modifier.testTag("home_quick_symptom_strip_card"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_quick_symptom_row_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
                Surface(
                    onClick = onLogSymptoms,
                    shape = MaterialTheme.shapes.small,
                    color = colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_quick_symptom_more_button"),
                ) {
                    Text(
                        text = stringResource(R.string.home_quick_symptom_more),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quickCategories.forEach { category ->
                    val selected = category in loggedTodayCodes
                    FilterChip(
                        selected = selected,
                        onClick = { onQuickToggleTodaySymptom(category) },
                        label = { Text(category.label) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = extended.periodContainer,
                            selectedLabelColor = extended.onPeriodContainer,
                            selectedLeadingIconColor = extended.onPeriodContainer,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_quick_toggle_${category.name.lowercase()}"),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Minimal-Click 1-Tap Feature Launcher
        SectionHeader(title = stringResource(R.string.home_quick_features_title))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickFeatureTile(
                title = stringResource(R.string.home_quick_calendar),
                icon = Icons.Outlined.CalendarMonth,
                containerColor = colorScheme.primaryContainer.copy(alpha = 0.65f),
                contentColor = colorScheme.onPrimaryContainer,
                onClick = onOpenCalendar,
                modifier = Modifier.testTag("home_feature_calendar_tile"),
            )
            QuickFeatureTile(
                title = stringResource(R.string.home_quick_symptoms),
                icon = Icons.Outlined.EditNote,
                containerColor = extended.wellnessContainer.copy(alpha = 0.75f),
                contentColor = extended.onWellnessContainer,
                onClick = onLogSymptoms,
                modifier = Modifier.testTag("home_quick_symptoms_tile"),
            )
            QuickFeatureTile(
                title = stringResource(R.string.home_quick_pain),
                icon = Icons.Outlined.Healing,
                containerColor = extended.periodContainer.copy(alpha = 0.75f),
                contentColor = extended.onPeriodContainer,
                onClick = onOpenPainRelief,
                modifier = Modifier.testTag("home_quick_pain_tile"),
            )
            QuickFeatureTile(
                title = stringResource(R.string.home_quick_mood),
                icon = Icons.Outlined.Mood,
                containerColor = extended.lutealContainer.copy(alpha = 0.85f),
                contentColor = extended.onLutealContainer,
                onClick = onLogSymptoms,
                modifier = Modifier.testTag("home_quick_mood_tile"),
            )
            QuickFeatureTile(
                title = stringResource(R.string.home_quick_journal),
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                containerColor = extended.follicularContainer.copy(alpha = 0.8f),
                contentColor = extended.onFollicularContainer,
                onClick = onOpenPhaseJournal,
                modifier = Modifier.testTag("home_feature_journal_tile"),
            )
            QuickFeatureTile(
                title = stringResource(R.string.home_quick_insights),
                icon = Icons.Outlined.Insights,
                containerColor = colorScheme.secondaryContainer,
                contentColor = colorScheme.onSecondaryContainer,
                onClick = onOpenInsights,
                modifier = Modifier.testTag("home_feature_insights_tile"),
            )
            QuickFeatureTile(
                title = stringResource(R.string.home_quick_reminders),
                icon = Icons.Outlined.NotificationsActive,
                containerColor = colorScheme.surfaceVariant,
                contentColor = colorScheme.onSurfaceVariant,
                onClick = onOpenReminders,
                modifier = Modifier.testTag("home_feature_reminders_tile"),
            )
            QuickFeatureTile(
                title = stringResource(R.string.home_quick_lifestage),
                icon = Icons.Outlined.FavoriteBorder,
                containerColor = colorScheme.surface,
                contentColor = colorScheme.primary,
                onClick = onOpenLifeStageCare,
                modifier = Modifier.testTag("home_feature_lifestage_tile"),
            )
        }
    }
}

@Composable
private fun QuickFeatureTile(
    title: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .width(96.dp)
            .heightIn(min = 82.dp),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Interactive Theme-Based Cycle Color Planner card.
 * Allows switching between CycleCare's 5 palettes and light/dark mode in 1 tap,
 * and shows the live 4-phase color plan synced across Hero Ring and Calendar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ThemeColorPlannerCard(
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val themeState = CycleCareThemeExtras.themeState
    val colorScheme = MaterialTheme.colorScheme

    CalmSectionCard(
        containerColor = colorScheme.surface,
        modifier = modifier.testTag("home_color_planner_card"),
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
                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = null,
                    tint = colorScheme.primary,
                )
                Column {
                    Text(
                        text = stringResource(R.string.home_color_planner_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.home_color_planner_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                onClick = themeState.onToggleDarkMode,
                shape = MaterialTheme.shapes.small,
                color = colorScheme.secondaryContainer,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_color_planner_mode_pill"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (themeState.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.cd_toggle_dark_mode),
                        tint = colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (themeState.isDark) "Dark" else "Light",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSecondaryContainer,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 1-Tap Theme Swatch Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemePalette.entries.forEach { palette ->
                val isSelected = palette == themeState.palette
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) colorScheme.primary else colorScheme.outlineVariant,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "palette_border_${palette.name}",
                )
                val selectCd = stringResource(R.string.home_color_planner_cd_select_theme, palette.displayName)
                Surface(
                    onClick = { themeState.onSetPalette(palette) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) colorScheme.primaryContainer.copy(alpha = 0.72f) else colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = selectCd }
                        .testTag("home_color_planner_palette_${palette.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(palette.swatchPrimary),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                        Text(
                            text = palette.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        // Live 4-Phase Color Plan Preview driven by active ThemePalette & Light/Dark mode
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PhaseColorPlanChip(
                label = stringResource(R.string.home_color_planner_phase_menstrual),
                accent = extended.periodMarker,
                container = extended.periodContainer,
                onContainer = extended.onPeriodContainer,
            )
            PhaseColorPlanChip(
                label = stringResource(R.string.home_color_planner_phase_follicular),
                accent = extended.follicularAccent,
                container = extended.follicularContainer,
                onContainer = extended.onFollicularContainer,
            )
            PhaseColorPlanChip(
                label = stringResource(R.string.home_color_planner_phase_ovulatory),
                accent = extended.wellnessTeal,
                container = extended.wellnessContainer,
                onContainer = extended.onWellnessContainer,
            )
            PhaseColorPlanChip(
                label = stringResource(R.string.home_color_planner_phase_luteal),
                accent = extended.lutealAccent,
                container = extended.lutealContainer,
                onContainer = extended.onLutealContainer,
            )
        }
    }
}

@Composable
private fun PhaseColorPlanChip(
    label: String,
    accent: Color,
    container: Color,
    onContainer: Color,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = onContainer,
            )
        }
    }
}

private fun buildTodayStatusSummary(
    todayCheckInFlow: String?,
    todayMood: String?,
    todayEnergy: String?,
    todaySymptomCodes: List<String>,
): String? {
    val parts = mutableListOf<String>()
    todayCheckInFlow?.let { raw ->
        val level = runCatching { DailyFlowLevel.valueOf(raw) }.getOrNull()
        if (level != null && level != DailyFlowLevel.NONE) {
            parts += "${level.label} flow"
        }
    }
    todayMood?.let { raw ->
        runCatching { DailyMoodOption.valueOf(raw).label }.getOrNull()?.let { parts += it }
    }
    todayEnergy?.let { raw ->
        runCatching { com.example.domain.model.DailyEnergyLevel.valueOf(raw).label }.getOrNull()?.let {
            parts += "$it energy"
        }
    }
    if (todaySymptomCodes.isNotEmpty()) {
        val labels = todaySymptomCodes.take(2).map { code ->
            runCatching { SymptomCategory.valueOf(code).label }.getOrDefault(code)
        }
        val extra = if (todaySymptomCodes.size > 2) " +${todaySymptomCodes.size - 2}" else ""
        parts += labels.joinToString(", ") + extra
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

