package com.example.features.calendar

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.domain.CalendarDayModel
import com.example.domain.model.CyclePhase
import com.example.ui.theme.CycleCareThemeExtras

@Immutable
internal data class CyclePhaseVisualStyle(
    val cellContainerColor: Color,
    val phaseMarkerColor: Color,
    val dayNumberColor: Color,
    val isDashedPredictedPeriod: Boolean = false,
)

@Composable
internal fun rememberDayPhaseVisualStyle(dayModel: CalendarDayModel): CyclePhaseVisualStyle {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme

    return when {
        dayModel.isLoggedPeriod -> CyclePhaseVisualStyle(
            cellContainerColor = extended.periodContainer.copy(alpha = 0.88f),
            phaseMarkerColor = extended.periodMarker,
            dayNumberColor = extended.onPeriodContainer,
        )
        dayModel.isPredictedPeriod || dayModel.predictedPhase == CyclePhase.MENSTRUAL -> CyclePhaseVisualStyle(
            cellContainerColor = extended.periodContainer.copy(alpha = 0.24f),
            phaseMarkerColor = extended.periodMarker.copy(alpha = 0.85f),
            dayNumberColor = colorScheme.onSurface,
            isDashedPredictedPeriod = true,
        )
        dayModel.isEstimatedOvulation -> CyclePhaseVisualStyle(
            cellContainerColor = extended.wellnessContainer.copy(alpha = 0.72f),
            phaseMarkerColor = extended.wellnessTeal,
            dayNumberColor = extended.onWellnessContainer,
        )
        dayModel.predictedPhase == CyclePhase.OVULATORY || dayModel.isEstimatedFertile -> CyclePhaseVisualStyle(
            cellContainerColor = extended.wellnessContainer.copy(alpha = 0.42f),
            phaseMarkerColor = extended.wellnessTeal,
            dayNumberColor = colorScheme.onSurface,
        )
        dayModel.predictedPhase == CyclePhase.FOLLICULAR -> CyclePhaseVisualStyle(
            cellContainerColor = extended.follicularContainer.copy(alpha = 0.65f),
            phaseMarkerColor = extended.follicularAccent,
            dayNumberColor = extended.onFollicularContainer,
        )
        dayModel.predictedPhase == CyclePhase.LUTEAL -> CyclePhaseVisualStyle(
            cellContainerColor = extended.lutealContainer.copy(alpha = 0.65f),
            phaseMarkerColor = extended.lutealAccent,
            dayNumberColor = extended.onLutealContainer,
        )
        dayModel.isPastCycleDay -> CyclePhaseVisualStyle(
            cellContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.48f),
            phaseMarkerColor = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            dayNumberColor = colorScheme.onSurfaceVariant,
        )
        else -> CyclePhaseVisualStyle(
            cellContainerColor = Color.Transparent,
            phaseMarkerColor = Color.Transparent,
            dayNumberColor = colorScheme.onSurface,
        )
    }
}

internal fun buildCalendarDayAccessibilityDescription(dayModel: CalendarDayModel): String = buildString {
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
