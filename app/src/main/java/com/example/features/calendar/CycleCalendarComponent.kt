package com.example.features.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CalendarDayModel
import com.example.domain.CalendarMonthModel
import com.example.domain.CycleCalculator
import com.example.domain.CycleSummaryMetrics
import com.example.domain.model.CyclePhase
import com.example.domain.model.FlowIntensity
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareTheme
import com.example.ui.theme.CycleCareThemeExtras

private val QuickCalendarSymptoms = listOf(
    SymptomCategory.CRAMPS,
    SymptomCategory.HEADACHE,
    SymptomCategory.FATIGUE,
    SymptomCategory.BLOATING,
    SymptomCategory.BACK_PAIN,
    SymptomCategory.BREAST_TENDERNESS,
    SymptomCategory.MOOD,
)

/**
 * Adaptive Material 3 calendar-based cycle tracking component combining the monthly grid
 * with a selected-date tracker for cycle start dates, flow intensity, and daily symptoms.
 */
@Composable
fun CycleTrackingCalendarComponent(
    monthModel: CalendarMonthModel,
    selectedDay: Int,
    selectedIsoDate: String,
    selectedDayModel: CalendarDayModel?,
    selectedFlowIntensity: FlowIntensity?,
    activeSymptomCategories: Set<SymptomCategory>,
    onSelectDay: (Int) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onMarkCycleStart: (String) -> Unit,
    onEditCycleDates: (String) -> Unit,
    onSelectFlowIntensity: (FlowIntensity) -> Unit,
    onToggleSymptomCategory: (SymptomCategory) -> Unit,
    onOpenFullSymptomSheet: (String) -> Unit,
    errorMessage: String? = null,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isExpanded = maxWidth >= 840.dp
        if (isExpanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                CycleCalendarCard(
                    monthModel = monthModel,
                    selectedDay = selectedDay,
                    onSelectDay = onSelectDay,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToToday = onJumpToToday,
                    modifier = Modifier.weight(1.1f),
                )
                SelectedDayQuickTrackerCard(
                    selectedIsoDate = selectedIsoDate,
                    selectedDayModel = selectedDayModel,
                    selectedFlowIntensity = selectedFlowIntensity,
                    activeSymptomCategories = activeSymptomCategories,
                    onMarkCycleStart = onMarkCycleStart,
                    onEditCycleDates = onEditCycleDates,
                    onSelectFlowIntensity = onSelectFlowIntensity,
                    onToggleSymptomCategory = onToggleSymptomCategory,
                    onOpenFullSymptomSheet = onOpenFullSymptomSheet,
                    errorMessage = errorMessage,
                    modifier = Modifier.weight(0.9f),
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CycleCalendarCard(
                    monthModel = monthModel,
                    selectedDay = selectedDay,
                    onSelectDay = onSelectDay,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToToday = onJumpToToday,
                )
                SelectedDayQuickTrackerCard(
                    selectedIsoDate = selectedIsoDate,
                    selectedDayModel = selectedDayModel,
                    selectedFlowIntensity = selectedFlowIntensity,
                    activeSymptomCategories = activeSymptomCategories,
                    onMarkCycleStart = onMarkCycleStart,
                    onEditCycleDates = onEditCycleDates,
                    onSelectFlowIntensity = onSelectFlowIntensity,
                    onToggleSymptomCategory = onToggleSymptomCategory,
                    onOpenFullSymptomSheet = onOpenFullSymptomSheet,
                    errorMessage = errorMessage,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectedDayQuickTrackerCard(
    selectedIsoDate: String,
    selectedDayModel: CalendarDayModel?,
    selectedFlowIntensity: FlowIntensity?,
    activeSymptomCategories: Set<SymptomCategory>,
    onMarkCycleStart: (String) -> Unit,
    onEditCycleDates: (String) -> Unit,
    onSelectFlowIntensity: (FlowIntensity) -> Unit,
    onToggleSymptomCategory: (SymptomCategory) -> Unit,
    onOpenFullSymptomSheet: (String) -> Unit,
    errorMessage: String? = null,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val isCycleStart = selectedDayModel?.isPeriodStart == true

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("calendar_quick_tracker_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Selected date & Cycle Day badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = stringResource(R.string.calendar_quick_track_title, selectedIsoDate),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                val cycleBadgeText = when {
                    isCycleStart -> stringResource(R.string.calendar_cycle_start_active)
                    selectedDayModel?.cycleDayNumber != null -> stringResource(
                        R.string.calendar_cycle_day_chip,
                        selectedDayModel.cycleDayNumber,
                    )
                    else -> null
                }
                if (cycleBadgeText != null) {
                    StatusPillBadge(
                        text = cycleBadgeText,
                        containerColor = if (isCycleStart) {
                            extended.periodContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (isCycleStart) {
                            extended.onPeriodContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        icon = if (isCycleStart) Icons.Outlined.Flag else null,
                        modifier = Modifier.testTag("calendar_selected_cycle_badge"),
                    )
                }
            }

            val showPredictedPhaseBadge = selectedDayModel?.predictedPhase != null &&
                selectedDayModel.isLoggedPeriod.not()
            val showPastCycleBadge = selectedDayModel?.isPastCycleDay == true &&
                selectedDayModel.cycleDayNumber != null
            if (showPredictedPhaseBadge || showPastCycleBadge) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    selectedDayModel?.predictedPhase?.takeIf { !selectedDayModel.isLoggedPeriod }?.let { phase ->
                        val (phaseBg, phaseFg) = when (phase) {
                            CyclePhase.MENSTRUAL -> extended.periodContainer to extended.onPeriodContainer
                            CyclePhase.FOLLICULAR -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            CyclePhase.OVULATORY -> extended.wellnessContainer to extended.onWellnessContainer
                            CyclePhase.LUTEAL -> extended.lavenderCard to extended.onLavenderCard
                            CyclePhase.GENERAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        StatusPillBadge(
                            text = stringResource(R.string.calendar_predicted_phase_label, phase.label),
                            containerColor = phaseBg,
                            contentColor = phaseFg,
                            icon = null,
                            modifier = Modifier.testTag("calendar_selected_predicted_phase_badge"),
                        )
                    }
                    if (showPastCycleBadge) {
                        StatusPillBadge(
                            text = stringResource(
                                R.string.calendar_past_cycle_badge,
                                selectedDayModel?.cycleDayNumber ?: 1,
                            ),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = null,
                            modifier = Modifier.testTag("calendar_selected_past_cycle_badge"),
                        )
                    }
                }
            }

            // Cycle Start Date 1-tap action + Edit Cycle button
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isCycleStart) {
                    FilledTonalButton(
                        onClick = { onEditCycleDates(selectedIsoDate) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("calendar_edit_cycle_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditCalendar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.calendar_edit_cycle_dates))
                    }
                } else {
                    FilledTonalButton(
                        onClick = { onMarkCycleStart(selectedIsoDate) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("calendar_mark_start_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EventAvailable,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.calendar_mark_cycle_start))
                    }
                    OutlinedButton(
                        onClick = { onEditCycleDates(selectedIsoDate) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("calendar_edit_cycle_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditCalendar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.calendar_edit_cycle_dates))
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_quick_error_banner"),
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Flow intensity selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WaterDrop,
                        contentDescription = null,
                        tint = extended.periodMarker,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.calendar_quick_flow_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlowIntensity.entries.forEach { flow ->
                        val isSelected = selectedFlowIntensity == flow
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectFlowIntensity(flow) },
                            leadingIcon = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.WaterDrop,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            },
                            label = { Text(flow.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = extended.periodContainer,
                                selectedLabelColor = extended.onPeriodContainer,
                                selectedLeadingIconColor = extended.onPeriodContainer,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_quick_flow_${flow.name.lowercase()}"),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Daily symptoms quick toggle chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.calendar_quick_symptoms_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickCalendarSymptoms.forEach { category ->
                        val active = category in activeSymptomCategories
                        FilterChip(
                            selected = active,
                            onClick = { onToggleSymptomCategory(category) },
                            leadingIcon = if (active) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            } else {
                                null
                            },
                            label = { Text(category.label) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_quick_symptom_${category.name.lowercase()}"),
                        )
                    }
                }
                OutlinedButton(
                    onClick = { onOpenFullSymptomSheet(selectedIsoDate) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("calendar_open_symptom_sheet_button"),
                ) {
                    Text(stringResource(R.string.calendar_quick_more_symptoms))
                }
            }
        }
    }
}

/**
 * Reusable visual monthly calendar component displaying tracked menstrual cycle days,
 * cycle start markers, flow intensity micro-bars, connected multi-day period spans,
 * cautious estimates, and smooth month toggling.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CycleCalendarCard(
    monthModel: CalendarMonthModel,
    selectedDay: Int,
    onSelectDay: (Int) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    var lastMonthKey by remember { mutableIntStateOf(monthModel.year * 12 + monthModel.month) }
    val currentMonthKey = monthModel.year * 12 + monthModel.month
    val direction = if (currentMonthKey >= lastMonthKey) 1 else -1

    CalmSectionCard(modifier = modifier.testTag("cycle_calendar_card")) {
        // Month navigation header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    lastMonthKey = currentMonthKey
                    onPreviousMonth()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("calendar_prev_month_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.calendar_prev_month),
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = monthModel.monthLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("calendar_month_label"),
                )
                Text(
                    text = stringResource(
                        R.string.calendar_month_summary,
                        monthModel.trackedPeriodDaysInMonth,
                        monthModel.symptomDaysInMonth,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            IconButton(
                onClick = {
                    lastMonthKey = currentMonthKey
                    onNextMonth()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("calendar_next_month_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.calendar_next_month),
                )
            }
        }

        if (monthModel.isMlBacked) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                StatusPillBadge(
                    text = stringResource(R.string.calendar_tflite_phases_badge),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    icon = null,
                    modifier = Modifier.testTag("calendar_tflite_phases_badge"),
                )
            }
        }

        if (!monthModel.isCurrentMonth) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AssistChip(
                    onClick = {
                        lastMonthKey = currentMonthKey
                        onJumpToToday()
                    },
                    label = { Text(stringResource(R.string.calendar_today)) },
                    modifier = Modifier.testTag("calendar_jump_today_button"),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Weekday column headers (Monday-first)
        val weekdays = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
        Row(modifier = Modifier.fillMaxWidth()) {
            weekdays.forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Animated monthly grid
        AnimatedContent(
            targetState = monthModel,
            transitionSpec = {
                (slideInHorizontally(animationSpec = tween(220)) { width -> direction * width / 4 } +
                    fadeIn(animationSpec = tween(220)))
                    .togetherWith(
                        slideOutHorizontally(animationSpec = tween(180)) { width -> -direction * width / 4 } +
                            fadeOut(animationSpec = tween(180)),
                    )
                    .using(SizeTransform(clip = false))
            },
            label = "calendar_month_transition",
        ) { targetMonth ->
            val cells: List<CalendarDayModel?> =
                List(targetMonth.leadingEmptyCells) { null } + targetMonth.days
            val rows = cells.chunked(7)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        for (col in 0 until 7) {
                            val dayModel = week.getOrNull(col)
                            if (dayModel == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f),
                                )
                            } else {
                                val prevInRowLogged = col > 0 && week.getOrNull(col - 1)?.isLoggedPeriod == true
                                val nextInRowLogged = col < 6 && week.getOrNull(col + 1)?.isLoggedPeriod == true
                                CalendarGridDayCell(
                                    dayModel = dayModel,
                                    isSelected = dayModel.dayOfMonth == selectedDay,
                                    connectLeft = dayModel.isLoggedPeriod && prevInRowLogged,
                                    connectRight = dayModel.isLoggedPeriod && nextInRowLogged,
                                    onClick = { onSelectDay(dayModel.dayOfMonth) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Distinct shape + text legend (never relies on color alone)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CalendarLegendItem("▸", extended.periodMarker, stringResource(R.string.calendar_legend_start))
            CalendarLegendItem("●", extended.periodMarker, stringResource(R.string.calendar_legend_logged))
            CalendarLegendItem("·", MaterialTheme.colorScheme.onSurfaceVariant, stringResource(R.string.calendar_legend_past_cycle))
            CalendarLegendItem("○", MaterialTheme.colorScheme.primary, stringResource(R.string.calendar_legend_predicted))
            CalendarLegendItem("▫", MaterialTheme.colorScheme.secondary, stringResource(R.string.calendar_legend_follicular))
            CalendarLegendItem("◎", extended.wellnessTeal, stringResource(R.string.calendar_legend_ovulation))
            CalendarLegendItem("△", extended.wellnessTeal, stringResource(R.string.calendar_legend_fertile))
            CalendarLegendItem("▪", extended.onLavenderCard, stringResource(R.string.calendar_legend_luteal))
            CalendarLegendItem("◇", MaterialTheme.colorScheme.secondary, stringResource(R.string.calendar_legend_symptoms))
        }
    }
}

@Composable
private fun CalendarGridDayCell(
    dayModel: CalendarDayModel,
    isSelected: Boolean,
    connectLeft: Boolean,
    connectRight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val primaryColor = MaterialTheme.colorScheme.primary

    val spanShape = RoundedCornerShape(
        topStart = if (connectLeft) 4.dp else 24.dp,
        bottomStart = if (connectLeft) 4.dp else 24.dp,
        topEnd = if (connectRight) 4.dp else 24.dp,
        bottomEnd = if (connectRight) 4.dp else 24.dp,
    )

    val periodTintAlpha = when (dayModel.flowIntensity) {
        FlowIntensity.HEAVY -> 1.0f
        FlowIntensity.MEDIUM -> 0.88f
        FlowIntensity.LIGHT -> 0.72f
        FlowIntensity.SPOTTING -> 0.55f
        null -> 0.85f
    }

    val spanBackground = when {
        dayModel.isLoggedPeriod -> extended.periodContainer.copy(alpha = periodTintAlpha)
        dayModel.predictedPhase == CyclePhase.OVULATORY ->
            extended.wellnessContainer.copy(alpha = if (dayModel.isEstimatedOvulation) 0.76f else 0.55f)
        dayModel.predictedPhase == CyclePhase.MENSTRUAL ->
            extended.periodContainer.copy(alpha = 0.28f)
        dayModel.predictedPhase == CyclePhase.FOLLICULAR ->
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
        dayModel.predictedPhase == CyclePhase.LUTEAL ->
            extended.lavenderCard.copy(alpha = 0.56f)
        dayModel.isEstimatedFertile -> extended.wellnessContainer.copy(alpha = 0.55f)
        dayModel.isPastCycleDay -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
        else -> Color.Transparent
    }

    val a11yDescription = buildString {
        append(dayModel.isoDate)
        if (dayModel.isToday) append(", today")
        if (dayModel.isPeriodStart) append(", cycle start date")
        if (dayModel.isLoggedPeriod) {
            append(", tracked menstrual period day")
            dayModel.flowIntensity?.let { append(" (${it.label} flow)") }
        }
        if (dayModel.isPastCycleDay) {
            append(", past cycle day")
            dayModel.cycleDayNumber?.let { append(" (Day $it)") }
        }
        if (dayModel.isPredictedPeriod) append(", predicted period estimate")
        if (dayModel.hasSymptom || dayModel.hasPainLog) append(", symptom logged")
        if (dayModel.isEstimatedFertile) append(", estimated fertile window")
        if (dayModel.isEstimatedOvulation) append(", peak ovulation estimate")
        if (dayModel.predictedPhase != null && !dayModel.isLoggedPeriod) {
            append(", ${dayModel.predictedPhase.label.lowercase()}")
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(vertical = 2.dp)
            .clip(spanShape)
            .background(spanBackground)
            .clickable(onClick = onClick)
            .semantics { contentDescription = a11yDescription }
            .testTag("calendar_day_${dayModel.dayOfMonth}"),
        contentAlignment = Alignment.Center,
    ) {
        // Selection ring, peak ovulation ring, predicted dashed circle, or today ring
        if (isSelected || dayModel.isPredictedPeriod || dayModel.isToday || dayModel.isEstimatedOvulation) {
            val ringColor = when {
                isSelected -> primaryColor
                dayModel.isEstimatedOvulation -> extended.wellnessTeal
                dayModel.isPredictedPeriod -> primaryColor.copy(alpha = 0.75f)
                else -> extended.wellnessTeal
            }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp),
            ) {
                drawCircle(
                    color = ringColor,
                    style = Stroke(
                        width = when {
                            isSelected -> 2.2.dp.toPx()
                            dayModel.isEstimatedOvulation -> 1.9.dp.toPx()
                            else -> 1.4.dp.toPx()
                        },
                        pathEffect = if (dayModel.isPredictedPeriod && !isSelected) {
                            PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        } else {
                            null
                        },
                    ),
                )
            }
        }

        // Cycle Start Date triangular flag accent at top-start
        if (dayModel.isPeriodStart) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 5.dp, top = 5.dp)
                    .size(7.dp),
            ) {
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, size.height / 2f)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path = path, color = extended.periodMarker)
            }
        }

        // Past cycle day subtle marker dot at top-end (for non-period past cycle days)
        if (dayModel.isPastCycleDay && !dayModel.isLoggedPeriod) {
            val pastDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 5.dp, top = 5.dp)
                    .size(4.5.dp),
            ) {
                drawCircle(color = pastDotColor)
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = dayModel.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = when {
                    isSelected || dayModel.isLoggedPeriod || dayModel.isToday -> FontWeight.SemiBold
                    else -> FontWeight.Normal
                },
                color = when {
                    dayModel.isLoggedPeriod -> extended.onPeriodContainer
                    isSelected -> primaryColor
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            // Multi-shape non-color-only indicators (flow micro-bars + symptom diamond + fertile triangle)
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (dayModel.isLoggedPeriod) {
                    val activeBars = when (dayModel.flowIntensity) {
                        FlowIntensity.SPOTTING -> 1
                        FlowIntensity.LIGHT -> 2
                        FlowIntensity.MEDIUM -> 3
                        FlowIntensity.HEAVY -> 4
                        null -> 2
                    }
                    Canvas(modifier = Modifier.size(width = 12.dp, height = 5.dp)) {
                        val gap = 1.5.dp.toPx()
                        val barWidth = (size.width - gap * 3) / 4f
                        for (i in 0 until 4) {
                            val color = if (i < activeBars) {
                                extended.periodMarker
                            } else {
                                extended.periodMarker.copy(alpha = 0.25f)
                            }
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(i * (barWidth + gap), 0f),
                                size = Size(barWidth, size.height),
                                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                            )
                        }
                    }
                }
                if (dayModel.hasSymptom || dayModel.hasPainLog) {
                    val diamondColor = MaterialTheme.colorScheme.secondary
                    Canvas(modifier = Modifier.size(6.dp)) {
                        val path = Path().apply {
                            moveTo(size.width / 2f, 0f)
                            lineTo(size.width, size.height / 2f)
                            lineTo(size.width / 2f, size.height)
                            lineTo(0f, size.height / 2f)
                            close()
                        }
                        drawPath(path = path, color = diamondColor)
                    }
                }
                if (dayModel.isEstimatedFertile) {
                    Canvas(modifier = Modifier.size(6.dp)) {
                        val path = Path().apply {
                            moveTo(size.width / 2f, 0f)
                            lineTo(size.width, size.height)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(path = path, color = extended.wellnessTeal)
                    }
                }
                if (!dayModel.isLoggedPeriod && !dayModel.isEstimatedFertile && !dayModel.isPredictedPeriod) {
                    when (dayModel.predictedPhase) {
                        CyclePhase.FOLLICULAR -> {
                            val follicularColor = MaterialTheme.colorScheme.secondary
                            Canvas(modifier = Modifier.size(5.dp)) {
                                drawRect(
                                    color = follicularColor,
                                    style = Stroke(width = 1.2.dp.toPx()),
                                )
                            }
                        }
                        CyclePhase.LUTEAL -> {
                            val lutealColor = extended.onLavenderCard.copy(alpha = 0.72f)
                            Canvas(modifier = Modifier.size(5.dp)) {
                                drawRect(color = lutealColor)
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLegendItem(
    symbol: String,
    symbolColor: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = symbol,
            color = symbolColor,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CycleCalendarCardPreview() {
    CycleCareTheme {
        val samplePeriods = listOf(
            PeriodEntryEntity(
                id = "p1",
                startDate = "2026-11-10",
                endDate = "2026-11-14",
                status = "completed",
            ),
        )
        val model = CycleCalculator.buildCalendarMonth(
            year = 2026,
            month = 11,
            todayIso = "2026-11-21",
            periods = samplePeriods,
            dayLogs = emptyList(),
            symptomDates = setOf("2026-11-10", "2026-11-18"),
            painDates = emptySet(),
            summary = CycleSummaryMetrics(predictedNextPeriodStart = "2026-12-08"),
        )
        CycleCalendarCard(
            monthModel = model,
            selectedDay = 12,
            onSelectDay = {},
            onPreviousMonth = {},
            onNextMonth = {},
            onJumpToToday = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

