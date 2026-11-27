package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CycleCareThemeExtras
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class CycleRingGeometry(
    val clampedCycleDay: Int,
    val safeCycleLength: Int,
    val earliestWindowDay: Int,
    val latestWindowDay: Int,
    val totalScaleDays: Int,
    val progressFraction: Float,
    val periodArcStartFraction: Float,
    val periodArcSweepFraction: Float,
    val fertileArcStartFraction: Float?,
    val fertileArcSweepFraction: Float?,
    val predictedWindowStartFraction: Float,
    val predictedWindowSweepFraction: Float,
    val targetDayFraction: Float,
    val isInPredictedWindow: Boolean,
    val isInFertileWindow: Boolean,
    val isPastPredictedWindow: Boolean,
)

fun computeCycleRingGeometry(
    currentCycleDay: Int,
    predictedCycleLengthDays: Int,
    uncertaintyDays: Int = 0,
    expectedPeriodDurationDays: Int = 5,
    fertileWindowStartDay: Int? = null,
    fertileWindowEndDay: Int? = null,
    isDelayedOrOverdue: Boolean = false,
): CycleRingGeometry {
    val safeCycleLength = predictedCycleLengthDays.coerceAtLeast(1)
    val safeUncertainty = uncertaintyDays.coerceAtLeast(0)
    val clampedCycleDay = currentCycleDay.coerceAtLeast(1)

    val earliestWindowDay = (safeCycleLength - safeUncertainty).coerceAtLeast(1)
    val latestWindowDay = safeCycleLength + safeUncertainty
    val totalScaleDays = latestWindowDay.coerceAtLeast(1)

    val progressFraction = (clampedCycleDay.toFloat() / totalScaleDays.toFloat()).coerceIn(0f, 1f)

    val safePeriodDuration = expectedPeriodDurationDays.coerceIn(1, safeCycleLength)
    val periodArcStartFraction = 0f
    val periodArcSweepFraction =
        (safePeriodDuration.toFloat() / totalScaleDays.toFloat()).coerceIn(0f, 1f)

    val fertileBounds = if (fertileWindowStartDay != null && fertileWindowEndDay != null && fertileWindowEndDay >= fertileWindowStartDay) {
        val fStart = fertileWindowStartDay.coerceIn(1, totalScaleDays)
        val fEnd = fertileWindowEndDay.coerceIn(fStart, totalScaleDays)
        val startFrac = ((fStart - 1).toFloat() / totalScaleDays.toFloat()).coerceIn(0f, 1f)
        val sweepFrac = ((fEnd - fStart + 1).toFloat() / totalScaleDays.toFloat())
            .coerceIn(0f, (1f - startFrac).coerceAtLeast(0f))
        startFrac to sweepFrac
    } else {
        null
    }

    val windowStartDay = if (safeUncertainty == 0) safeCycleLength else earliestWindowDay
    val predictedWindowStartFraction =
        ((windowStartDay - 1).toFloat() / totalScaleDays.toFloat()).coerceIn(0f, 1f)
    val predictedWindowSweepFraction =
        ((latestWindowDay - windowStartDay + 1).toFloat() / totalScaleDays.toFloat())
            .coerceIn(0f, (1f - predictedWindowStartFraction).coerceAtLeast(0f))

    val targetDayFraction = (safeCycleLength.toFloat() / totalScaleDays.toFloat()).coerceIn(0f, 1f)

    val isPastPredictedWindow = isDelayedOrOverdue || clampedCycleDay > latestWindowDay
    val isInPredictedWindow = !isPastPredictedWindow && clampedCycleDay in earliestWindowDay..latestWindowDay
    val isInFertileWindow = !isPastPredictedWindow &&
        fertileWindowStartDay != null &&
        fertileWindowEndDay != null &&
        clampedCycleDay in fertileWindowStartDay..fertileWindowEndDay

    return CycleRingGeometry(
        clampedCycleDay = clampedCycleDay,
        safeCycleLength = safeCycleLength,
        earliestWindowDay = earliestWindowDay,
        latestWindowDay = latestWindowDay,
        totalScaleDays = totalScaleDays,
        progressFraction = progressFraction,
        periodArcStartFraction = periodArcStartFraction,
        periodArcSweepFraction = periodArcSweepFraction,
        fertileArcStartFraction = fertileBounds?.first,
        fertileArcSweepFraction = fertileBounds?.second,
        predictedWindowStartFraction = predictedWindowStartFraction,
        predictedWindowSweepFraction = predictedWindowSweepFraction,
        targetDayFraction = targetDayFraction,
        isInPredictedWindow = isInPredictedWindow,
        isInFertileWindow = isInFertileWindow,
        isPastPredictedWindow = isPastPredictedWindow,
    )
}

/**
 * Custom Material 3 composable built around [CircularProgressIndicator] to visualize the
 * user's current cycle day within their predicted cycle length and predicted period window
 * (plus optional menstrual and fertile phase spans).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CycleDayCircularProgressIndicator(
    currentCycleDay: Int,
    predictedCycleLengthDays: Int,
    modifier: Modifier = Modifier,
    uncertaintyDays: Int = 0,
    expectedPeriodDurationDays: Int = 5,
    fertileWindowStartDay: Int? = null,
    fertileWindowEndDay: Int? = null,
    isDelayedOrOverdue: Boolean = false,
    ringSize: Dp = 152.dp,
    strokeWidth: Dp = 12.dp,
    showWindowLegend: Boolean = true,
    progressTestTag: String = "cycle_day_circular_progress",
) {
    val extended = CycleCareThemeExtras.colors
    val colorScheme = MaterialTheme.colorScheme

    val geometry = remember(
        currentCycleDay,
        predictedCycleLengthDays,
        uncertaintyDays,
        expectedPeriodDurationDays,
        fertileWindowStartDay,
        fertileWindowEndDay,
        isDelayedOrOverdue,
    ) {
        computeCycleRingGeometry(
            currentCycleDay = currentCycleDay,
            predictedCycleLengthDays = predictedCycleLengthDays,
            uncertaintyDays = uncertaintyDays,
            expectedPeriodDurationDays = expectedPeriodDurationDays,
            fertileWindowStartDay = fertileWindowStartDay,
            fertileWindowEndDay = fertileWindowEndDay,
            isDelayedOrOverdue = isDelayedOrOverdue,
        )
    }

    val animatedProgress by animateFloatAsState(
        targetValue = geometry.progressFraction,
        animationSpec = spring(
            stiffness = Spring.StiffnessMediumLow,
            dampingRatio = Spring.DampingRatioNoBouncy,
        ),
        label = "cycle_day_ring_progress",
    )

    val activeProgressColor = when {
        geometry.isPastPredictedWindow -> extended.safetyAccent
        geometry.isInPredictedWindow -> extended.periodMarker
        geometry.isInFertileWindow -> extended.wellnessTeal
        else -> colorScheme.primary
    }

    val statusChipColors = when {
        geometry.isPastPredictedWindow -> extended.safetyContainer to extended.onSafetyContainer
        geometry.isInPredictedWindow -> extended.periodContainer to extended.onPeriodContainer
        geometry.isInFertileWindow -> extended.wellnessContainer to extended.onWellnessContainer
        else -> colorScheme.secondaryContainer to colorScheme.onSecondaryContainer
    }

    val statusText = when {
        geometry.isPastPredictedWindow -> stringResource(R.string.cycle_ring_status_past_window)
        geometry.isInPredictedWindow -> stringResource(R.string.cycle_ring_status_in_window)
        geometry.isInFertileWindow -> stringResource(R.string.cycle_ring_status_fertile)
        else -> stringResource(
            R.string.cycle_ring_window_days,
            geometry.earliestWindowDay,
            geometry.latestWindowDay,
        )
    }

    val accessibilityLabel = stringResource(
        R.string.cycle_ring_cd,
        geometry.clampedCycleDay,
        geometry.safeCycleLength,
        geometry.earliestWindowDay,
        geometry.latestWindowDay,
    )

    val baseTrackColor = colorScheme.surfaceVariant
    val periodBandColor = extended.periodMarker.copy(alpha = 0.20f)
    val fertileBandColor = extended.wellnessTeal.copy(alpha = 0.34f)
    val predictedWindowColor = extended.periodMarker.copy(alpha = 0.34f)
    val targetTickColor = extended.periodMarker
    val surfaceColor = colorScheme.surface

    Column(
        modifier = modifier.semantics { contentDescription = accessibilityLabel },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(ringSize),
            contentAlignment = Alignment.Center,
        ) {
            // Layer 1: Segmented cycle track & predicted window arc
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = strokeWidth.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(
                    width = (size.width - strokePx).coerceAtLeast(1f),
                    height = (size.height - strokePx).coerceAtLeast(1f),
                )
                val topLeft = Offset(inset, inset)
                val arcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                val flatStroke = Stroke(width = strokePx, cap = StrokeCap.Butt)

                // Full background track
                drawArc(
                    color = baseTrackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = arcStroke,
                )

                // Menstrual phase early arc
                if (geometry.periodArcSweepFraction > 0f) {
                    drawArc(
                        color = periodBandColor,
                        startAngle = -90f + geometry.periodArcStartFraction * 360f,
                        sweepAngle = geometry.periodArcSweepFraction * 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = flatStroke,
                    )
                }

                // Fertile window arc (when available)
                val fStart = geometry.fertileArcStartFraction
                val fSweep = geometry.fertileArcSweepFraction
                if (fStart != null && fSweep != null && fSweep > 0f) {
                    drawArc(
                        color = fertileBandColor,
                        startAngle = -90f + fStart * 360f,
                        sweepAngle = fSweep * 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = arcStroke,
                    )
                }

                // Predicted period window span arc
                if (geometry.predictedWindowSweepFraction > 0f) {
                    drawArc(
                        color = predictedWindowColor,
                        startAngle = -90f + geometry.predictedWindowStartFraction * 360f,
                        sweepAngle = geometry.predictedWindowSweepFraction * 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = arcStroke,
                    )
                }

                // Expected target day radial tick mark on the predicted cycle day
                val targetAngleRad = (-90f + geometry.targetDayFraction * 360f) * (PI / 180.0)
                val ringRadius = (arcSize.width / 2f).coerceAtLeast(1f)
                val center = Offset(size.width / 2f, size.height / 2f)
                val innerTickRadius = (ringRadius - strokePx * 0.55f).coerceAtLeast(0f)
                val outerTickRadius = ringRadius + strokePx * 0.55f
                drawLine(
                    color = targetTickColor,
                    start = Offset(
                        x = center.x + (innerTickRadius * cos(targetAngleRad)).toFloat(),
                        y = center.y + (innerTickRadius * sin(targetAngleRad)).toFloat(),
                    ),
                    end = Offset(
                        x = center.x + (outerTickRadius * cos(targetAngleRad)).toFloat(),
                        y = center.y + (outerTickRadius * sin(targetAngleRad)).toFloat(),
                    ),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Layer 2: Material 3 CircularProgressIndicator showing animated current cycle day progress
            CircularProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(progressTestTag),
                color = activeProgressColor,
                trackColor = Color.Transparent,
                strokeWidth = strokeWidth,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
            )

            // Layer 3: Current-day indicator bead at the sweep tip
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = strokeWidth.toPx()
                val ringRadius = ((size.width - strokePx) / 2f).coerceAtLeast(1f)
                val center = Offset(size.width / 2f, size.height / 2f)
                val tipAngleRad = (-90f + animatedProgress * 360f) * (PI / 180.0)
                val tipPos = Offset(
                    x = center.x + (ringRadius * cos(tipAngleRad)).toFloat(),
                    y = center.y + (ringRadius * sin(tipAngleRad)).toFloat(),
                )
                drawCircle(
                    color = surfaceColor,
                    radius = strokePx * 0.58f,
                    center = tipPos,
                )
                drawCircle(
                    color = activeProgressColor,
                    radius = strokePx * 0.38f,
                    center = tipPos,
                )
            }

            // Layer 4: Crisp center day & predicted window badge
            Column(
                modifier = Modifier
                    .padding(horizontal = strokeWidth + 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.cycle_ring_center_day, geometry.clampedCycleDay),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("cycle_ring_center_day_text"),
                )
                Text(
                    text = stringResource(R.string.cycle_ring_of_predicted, geometry.safeCycleLength),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(5.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = statusChipColors.first,
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusChipColors.second,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("cycle_ring_status_badge"),
                    )
                }
            }
        }

        if (showWindowLegend) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CycleRingLegendItem(
                    dotColor = activeProgressColor,
                    label = stringResource(R.string.cycle_ring_legend_current_day, geometry.clampedCycleDay),
                )
                CycleRingLegendItem(
                    dotColor = extended.periodMarker,
                    label = stringResource(
                        R.string.cycle_ring_legend_predicted_window,
                        geometry.earliestWindowDay,
                        geometry.latestWindowDay,
                    ),
                )
                if (fertileWindowStartDay != null && fertileWindowEndDay != null && fertileWindowEndDay >= fertileWindowStartDay) {
                    CycleRingLegendItem(
                        dotColor = extended.wellnessTeal,
                        label = stringResource(
                            R.string.cycle_ring_legend_fertile_window,
                            fertileWindowStartDay,
                            fertileWindowEndDay,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CycleRingLegendItem(
    dotColor: Color,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color = dotColor, shape = CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
