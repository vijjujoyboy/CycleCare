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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.CalendarDayModel
import com.example.domain.CalendarMonthModel
import com.example.domain.model.FlowIntensity
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras

/**
 * Clean month-view calendar grid card with color-coded phase markers and unified legend.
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
        // Streamlined month navigation header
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

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = monthModel.monthLabel,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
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

        if (monthModel.isMlBacked || !monthModel.isCurrentMonth) {
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (monthModel.isMlBacked) {
                    StatusPillBadge(
                        text = stringResource(R.string.calendar_tflite_phases_badge),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        icon = null,
                        modifier = Modifier.testTag("calendar_tflite_phases_badge"),
                    )
                }
                if (!monthModel.isCurrentMonth) {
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
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Clean Month-View Grid Container
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Weekday header strip (Monday-first)
                val weekdays = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                ) {
                    weekdays.forEach { day ->
                        Text(
                            text = day,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Animated month-view grid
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

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        rows.forEachIndexed { rowIndex, week ->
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
                                                .height(54.dp),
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
                            if (rowIndex < rows.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Unified Color-Coded Phase Legend
        CyclePhaseColorLegend(
            periodColor = extended.periodMarker,
            follicularColor = MaterialTheme.colorScheme.secondary,
            ovulationColor = extended.wellnessTeal,
            lutealColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
            pastCycleColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            symptomColor = MaterialTheme.colorScheme.secondary,
        )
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
    val phaseStyle = rememberDayPhaseVisualStyle(dayModel)

    val cellShape = RoundedCornerShape(
        topStart = if (connectLeft) 2.dp else 10.dp,
        bottomStart = if (connectLeft) 2.dp else 10.dp,
        topEnd = if (connectRight) 2.dp else 10.dp,
        bottomEnd = if (connectRight) 2.dp else 10.dp,
    )

    val a11yDescription = remember(dayModel) { buildCalendarDayAccessibilityDescription(dayModel) }

    Box(
        modifier = modifier
            .height(54.dp)
            .padding(
                start = if (connectLeft) 0.dp else 2.dp,
                end = if (connectRight) 0.dp else 2.dp,
                top = 1.dp,
                bottom = 1.dp,
            )
            .clip(cellShape)
            .background(phaseStyle.cellContainerColor)
            .clickable(onClick = onClick)
            .semantics { contentDescription = a11yDescription }
            .testTag("calendar_day_${dayModel.dayOfMonth}"),
    ) {
        // Selection highlight border, predicted period dashed outline, or peak ovulation ring
        if (isSelected || phaseStyle.isDashedPredictedPeriod || dayModel.isEstimatedOvulation) {
            val strokeColor = when {
                isSelected -> primaryColor
                dayModel.isEstimatedOvulation -> extended.wellnessTeal
                else -> phaseStyle.phaseMarkerColor
            }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(1.5.dp),
            ) {
                drawRoundRect(
                    color = strokeColor,
                    cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                    style = Stroke(
                        width = when {
                            isSelected -> 2.dp.toPx()
                            dayModel.isEstimatedOvulation -> 1.5.dp.toPx()
                            else -> 1.2.dp.toPx()
                        },
                        pathEffect = if (phaseStyle.isDashedPredictedPeriod && !isSelected) {
                            PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f)
                        } else {
                            null
                        },
                    ),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top micro-header: cycle day subscript on left, symptom indicator dot on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (dayModel.cycleDayNumber != null) {
                    Text(
                        text = if (dayModel.isPeriodStart) "d1" else "d${dayModel.cycleDayNumber}",
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        fontWeight = if (dayModel.isPeriodStart) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            dayModel.isPeriodStart -> extended.periodMarker
                            dayModel.isLoggedPeriod -> extended.onPeriodContainer.copy(alpha = 0.85f)
                            isSelected -> primaryColor
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        },
                    )
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }

                if (dayModel.hasSymptom || dayModel.hasPainLog) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary),
                    )
                }
            }

            // Center day number with clean Today highlight
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        when {
                            dayModel.isToday && !dayModel.isLoggedPeriod -> primaryColor
                            else -> Color.Transparent
                        },
                    )
                    .padding(horizontal = if (dayModel.isToday && !dayModel.isLoggedPeriod) 5.dp else 0.dp, vertical = 1.dp),
            ) {
                Text(
                    text = dayModel.dayOfMonth.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = when {
                        isSelected || dayModel.isToday || dayModel.isLoggedPeriod -> FontWeight.Bold
                        else -> FontWeight.Medium
                    },
                    color = when {
                        dayModel.isToday && !dayModel.isLoggedPeriod -> MaterialTheme.colorScheme.onPrimary
                        isSelected && !dayModel.isLoggedPeriod -> primaryColor
                        else -> phaseStyle.dayNumberColor
                    },
                )
            }

            // Bottom color-coded phase marker strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    dayModel.isLoggedPeriod -> {
                        val activeDots = when (dayModel.flowIntensity) {
                            FlowIntensity.SPOTTING -> 1
                            FlowIntensity.LIGHT -> 2
                            FlowIntensity.MEDIUM -> 3
                            FlowIntensity.HEAVY -> 4
                            null -> 2
                        }
                        Canvas(modifier = Modifier.size(width = 18.dp, height = 3.5.dp)) {
                            val gap = 1.5.dp.toPx()
                            val segWidth = (size.width - gap * 3) / 4f
                            for (i in 0 until 4) {
                                drawRoundRect(
                                    color = if (i < activeDots) {
                                        phaseStyle.phaseMarkerColor
                                    } else {
                                        phaseStyle.phaseMarkerColor.copy(alpha = 0.25f)
                                    },
                                    topLeft = Offset(i * (segWidth + gap), 0f),
                                    size = Size(segWidth, size.height),
                                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                                )
                            }
                        }
                    }
                    dayModel.isEstimatedOvulation -> {
                        // Distinct ovulation target marker: bar + bright center circle
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 6.dp, height = 3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(phaseStyle.phaseMarkerColor),
                            )
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(phaseStyle.phaseMarkerColor),
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = 6.dp, height = 3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(phaseStyle.phaseMarkerColor),
                            )
                        }
                    }
                    phaseStyle.phaseMarkerColor != Color.Transparent -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(phaseStyle.phaseMarkerColor),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CyclePhaseColorLegend(
    periodColor: Color,
    follicularColor: Color,
    ovulationColor: Color,
    lutealColor: Color,
    pastCycleColor: Color,
    symptomColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_phase_legend"),
    ) {
        FlowRow(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LegendSwatchItem(
                swatchColor = periodColor,
                label = stringResource(R.string.calendar_legend_logged),
            )
            LegendSwatchItem(
                swatchColor = periodColor,
                label = stringResource(R.string.calendar_legend_predicted),
                isDashed = true,
            )
            LegendSwatchItem(
                swatchColor = follicularColor,
                label = stringResource(R.string.calendar_legend_follicular),
            )
            LegendSwatchItem(
                swatchColor = ovulationColor,
                label = stringResource(R.string.calendar_legend_ovulation),
                isRing = true,
            )
            LegendSwatchItem(
                swatchColor = ovulationColor.copy(alpha = 0.72f),
                label = stringResource(R.string.calendar_legend_fertile),
            )
            LegendSwatchItem(
                swatchColor = lutealColor,
                label = stringResource(R.string.calendar_legend_luteal),
            )
            LegendSwatchItem(
                swatchColor = pastCycleColor,
                label = stringResource(R.string.calendar_legend_past_cycle),
            )
            LegendSwatchItem(
                swatchColor = symptomColor,
                label = stringResource(R.string.calendar_legend_symptoms),
                isTopDot = true,
            )
        }
    }
}

@Composable
private fun LegendSwatchItem(
    swatchColor: Color,
    label: String,
    isDashed: Boolean = false,
    isRing: Boolean = false,
    isTopDot: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        when {
            isDashed -> {
                Canvas(modifier = Modifier.size(10.dp)) {
                    drawCircle(
                        color = swatchColor,
                        style = Stroke(
                            width = 1.6.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f), 0f),
                        ),
                    )
                }
            }
            isRing -> {
                Canvas(modifier = Modifier.size(10.dp)) {
                    drawCircle(color = swatchColor, style = Stroke(width = 1.8.dp.toPx()))
                    drawCircle(color = swatchColor, radius = size.minDimension * 0.24f)
                }
            }
            isTopDot -> {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(swatchColor),
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .size(width = 12.dp, height = 6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(swatchColor),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
