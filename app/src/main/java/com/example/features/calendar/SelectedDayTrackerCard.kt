package com.example.features.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CalendarDayModel
import com.example.domain.CycleCalculator
import com.example.domain.model.CyclePhase
import com.example.domain.model.FlowIntensity
import com.example.domain.model.SymptomCategory
import com.example.ui.components.StatusPillBadge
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
 * Selected-day summary and quick tracker card placed beside or below the month-view grid.
 */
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
    selectedDaySummaryContent: (@Composable () -> Unit)? = null,
    onOpenDateDetails: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val isCycleStart = selectedDayModel?.isPeriodStart == true
    val friendlyDate = remember(selectedIsoDate) { CycleCalculator.formatFriendlyDate(selectedIsoDate) }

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
            val selectedPhaseStyle = selectedDayModel?.let { rememberDayPhaseVisualStyle(it) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (selectedPhaseStyle != null &&
                        selectedPhaseStyle.phaseMarkerColor != Color.Transparent
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(selectedPhaseStyle.phaseMarkerColor),
                        )
                    }
                    Column {
                        Text(
                            text = friendlyDate,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (friendlyDate != selectedIsoDate) {
                            Text(
                                text = selectedIsoDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isCycleStart || selectedDayModel?.isLoggedPeriod == true) {
                    FilledTonalButton(
                        onClick = { onEditCycleDates(selectedIsoDate) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("calendar_edit_cycle_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditCalendar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.calendar_edit_cycle_dates), maxLines = 1)
                    }
                } else {
                    FilledTonalButton(
                        onClick = { onMarkCycleStart(selectedIsoDate) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("calendar_mark_start_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EventAvailable,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.calendar_mark_cycle_start), maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { onOpenFullSymptomSheet(selectedIsoDate) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("calendar_log_symptoms_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.home_action_log_symptoms), maxLines = 1)
                }
            }

            if (!isCycleStart && selectedDayModel?.isLoggedPeriod != true) {
                OutlinedButton(
                    onClick = { onEditCycleDates(selectedIsoDate) },
                    modifier = Modifier
                        .fillMaxWidth()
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

            if (selectedDaySummaryContent != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        selectedDaySummaryContent()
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

            Text(
                text = stringResource(R.string.calendar_quick_update_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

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
            }

            if (onOpenDateDetails != null) {
                OutlinedButton(
                    onClick = onOpenDateDetails,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("calendar_date_details_button"),
                ) {
                    Text(stringResource(R.string.calendar_view_details))
                }
            }
        }
    }
}
