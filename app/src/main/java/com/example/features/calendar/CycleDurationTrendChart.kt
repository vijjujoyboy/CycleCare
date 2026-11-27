package com.example.features.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.MonthlyCycleDurationPoint
import com.example.domain.MonthlyCycleDurationTrendsModel
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras
import kotlin.math.abs
import kotlin.math.ceil

enum class CycleDurationTrendMetric {
    CYCLE_LENGTH,
    PERIOD_DURATION,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CycleDurationTrendChartCard(
    trends: MonthlyCycleDurationTrendsModel,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors

    var selectedMetric by remember(trends.hasCycleLengthData, trends.averagePeriodDurationDays) {
        mutableStateOf(
            if (trends.hasCycleLengthData || trends.averagePeriodDurationDays == null) {
                CycleDurationTrendMetric.CYCLE_LENGTH
            } else {
                CycleDurationTrendMetric.PERIOD_DURATION
            },
        )
    }

    var inspectedIndex by remember(trends.points, selectedMetric, trends.defaultInspectedIndex) {
        val lastMatching = trends.points.lastOrNull { pt ->
            when (selectedMetric) {
                CycleDurationTrendMetric.CYCLE_LENGTH -> pt.cycleLengthDays != null
                CycleDurationTrendMetric.PERIOD_DURATION -> pt.periodDurationDays != null
            }
        }?.index
        mutableStateOf(lastMatching ?: trends.defaultInspectedIndex)
    }

    val inspectedPoint = remember(trends.points, inspectedIndex) {
        inspectedIndex?.let { idx -> trends.points.getOrNull(idx) }
    }

    CalmSectionCard(
        modifier = modifier.testTag("calendar_cycle_duration_chart_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.calendar_duration_trend_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.calendar_duration_trend_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            val avgText = when {
                trends.averageCycleLengthDays != null && trends.averagePeriodDurationDays != null ->
                    stringResource(
                        R.string.calendar_duration_avg_both_badge,
                        trends.averageCycleLengthDays,
                        trends.averagePeriodDurationDays,
                    )
                trends.averageCycleLengthDays != null ->
                    stringResource(R.string.calendar_duration_avg_cycle_badge, trends.averageCycleLengthDays)
                trends.averagePeriodDurationDays != null ->
                    stringResource(R.string.calendar_duration_avg_period_badge, trends.averagePeriodDurationDays)
                else -> stringResource(R.string.calendar_duration_avg_pending_badge)
            }
            StatusPillBadge(
                text = avgText,
                containerColor = extended.lavenderCard,
                contentColor = extended.onLavenderCard,
                icon = Icons.Outlined.BarChart,
                modifier = Modifier.testTag("cycle_trend_average_badge"),
            )
        }

        if (!trends.hasAnyPeriodData ||
            (!trends.hasCycleLengthData && trends.averagePeriodDurationDays == null)
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cycle_trend_empty_state"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timeline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.calendar_duration_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.calendar_duration_empty_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            return@CalmSectionCard
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Metric switcher chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = selectedMetric == CycleDurationTrendMetric.CYCLE_LENGTH,
                onClick = { selectedMetric = CycleDurationTrendMetric.CYCLE_LENGTH },
                label = { Text(stringResource(R.string.calendar_duration_metric_cycle)) },
                modifier = Modifier.testTag("cycle_trend_metric_cycle"),
            )
            FilterChip(
                selected = selectedMetric == CycleDurationTrendMetric.PERIOD_DURATION,
                onClick = { selectedMetric = CycleDurationTrendMetric.PERIOD_DURATION },
                label = { Text(stringResource(R.string.calendar_duration_metric_period)) },
                modifier = Modifier.testTag("cycle_trend_metric_period"),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        val isCycleMetric = selectedMetric == CycleDurationTrendMetric.CYCLE_LENGTH
        val hasMetricData = if (isCycleMetric) {
            trends.points.any { it.cycleLengthDays != null }
        } else {
            trends.points.any { it.periodDurationDays != null }
        }

        if (!hasMetricData) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cycle_trend_metric_empty"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = if (isCycleMetric) {
                        stringResource(R.string.calendar_duration_need_two_cycles)
                    } else {
                        stringResource(R.string.calendar_duration_need_end_date)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
            return@CalmSectionCard
        }

        // Compute clean Y-axis scale bounds
        val values = trends.points.mapNotNull {
            if (isCycleMetric) it.cycleLengthDays else it.periodDurationDays
        }
        val referenceLineValue = if (isCycleMetric) 28f else 5f
        val minY = if (isCycleMetric) {
            val rawMin = (values.minOrNull() ?: 21).coerceAtMost(21)
            ((rawMin - 2) / 5) * 5
        } else {
            0
        }.toFloat()
        val maxY = if (isCycleMetric) {
            val rawMax = (values.maxOrNull() ?: 35).coerceAtLeast(35)
            (ceil((rawMax + 2) / 5.0) * 5.0).toFloat()
        } else {
            val rawMax = (values.maxOrNull() ?: 8).coerceAtLeast(8)
            (ceil((rawMax + 1) / 2.0) * 2.0).toFloat()
        }
        val midY = ((minY + maxY) / 2f).toInt()

        val barPrimary = if (isCycleMetric) MaterialTheme.colorScheme.primary else extended.periodMarker
        val lineAccent = if (isCycleMetric) extended.wellnessTeal else MaterialTheme.colorScheme.primary
        val gridColor = MaterialTheme.colorScheme.outlineVariant
        val refLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)
        val dotInnerColor = MaterialTheme.colorScheme.surface
        val emptySlotColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)

        val chartSemanticSummary = buildString {
            append(
                if (isCycleMetric) {
                    "Monthly cycle length trend chart"
                } else {
                    "Monthly period duration trend chart"
                },
            )
            trends.averageCycleLengthDays?.let { append(", average cycle $it days") }
            trends.averagePeriodDurationDays?.let { append(", average period $it days") }
            append(".")
        }

        // Legend row
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 12.dp, height = 10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(barPrimary),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isCycleMetric) {
                        stringResource(R.string.calendar_duration_legend_cycle_bar)
                    } else {
                        stringResource(R.string.calendar_duration_legend_period_bar)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(lineAccent),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isCycleMetric) {
                        stringResource(R.string.calendar_duration_legend_ref_cycle)
                    } else {
                        stringResource(R.string.calendar_duration_legend_ref_period)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Y-axis scale labels
            Column(
                modifier = Modifier
                    .width(28.dp)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = "${maxY.toInt()}d",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${midY}d",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${minY.toInt()}d",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("cycle_duration_chart_canvas")
                    .semantics { contentDescription = chartSemanticSummary }
                    .pointerInput(trends.points) {
                        fun pickNearest(touchX: Float) {
                            if (trends.points.isEmpty()) return
                            val slotWidth = size.width.toFloat() / trends.points.size.toFloat()
                            val nearest = trends.points.minByOrNull { pt ->
                                val ptX = (pt.index + 0.5f) * slotWidth
                                abs(ptX - touchX)
                            }
                            if (nearest != null) {
                                inspectedIndex = nearest.index
                            }
                        }
                        detectTapGestures { offset -> pickNearest(offset.x) }
                    }
                    .pointerInput(trends.points) {
                        fun pickNearest(touchX: Float) {
                            if (trends.points.isEmpty()) return
                            val slotWidth = size.width.toFloat() / trends.points.size.toFloat()
                            val nearest = trends.points.minByOrNull { pt ->
                                val ptX = (pt.index + 0.5f) * slotWidth
                                abs(ptX - touchX)
                            }
                            if (nearest != null) {
                                inspectedIndex = nearest.index
                            }
                        }
                        detectHorizontalDragGestures { change, _ -> pickNearest(change.position.x) }
                    },
            ) {
                val count = trends.points.size
                if (count == 0) return@Canvas

                val topPad = 12.dp.toPx()
                val bottomPad = 10.dp.toPx()
                val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val slotWidth = size.width / count.toFloat()
                val span = (maxY - minY).coerceAtLeast(1f)

                fun yForValue(v: Float): Float {
                    val norm = ((v - minY) / span).coerceIn(0f, 1f)
                    return topPad + (1f - norm) * plotHeight
                }

                // 1. Horizontal Y-axis grid lines
                val gridDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                listOf(minY, midY.toFloat(), maxY).forEachIndexed { idx, level ->
                    val y = yForValue(level)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (idx == 0) null else gridDash,
                    )
                }

                // 2. Typical reference baseline (28d for cycle length / 5d for period duration)
                if (referenceLineValue in minY..maxY) {
                    val refY = yForValue(referenceLineValue)
                    drawLine(
                        color = refLineColor,
                        start = Offset(0f, refY),
                        end = Offset(size.width, refY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                    )
                }

                // 3. Monthly bars + collect trend-line coordinates
                val barWidth = (slotWidth * 0.44f).coerceIn(14.dp.toPx(), 34.dp.toPx())
                val baselineY = topPad + plotHeight
                val nodeOffsets = mutableListOf<Pair<MonthlyCycleDurationPoint, Offset>>()

                trends.points.forEach { pt ->
                    val centerX = (pt.index + 0.5f) * slotWidth
                    val isInspected = inspectedPoint?.index == pt.index
                    val metricVal = if (isCycleMetric) pt.cycleLengthDays else pt.periodDurationDays

                    if (isInspected) {
                        drawRoundRect(
                            color = barPrimary.copy(alpha = 0.08f),
                            topLeft = Offset(pt.index * slotWidth + 2.dp.toPx(), topPad),
                            size = Size((slotWidth - 4.dp.toPx()).coerceAtLeast(4f), plotHeight),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        )
                    }

                    if (metricVal != null) {
                        val topY = yForValue(metricVal.toFloat())
                        val barHeight = (baselineY - topY).coerceAtLeast(6.dp.toPx())
                        val alphaTop = if (isInspected) 0.92f else 0.62f
                        val alphaBottom = if (isInspected) 0.48f else 0.24f

                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    barPrimary.copy(alpha = alphaTop),
                                    barPrimary.copy(alpha = alphaBottom),
                                ),
                                startY = topY,
                                endY = baselineY,
                            ),
                            topLeft = Offset(centerX - barWidth / 2f, topY),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        )

                        nodeOffsets += pt to Offset(centerX, topY)
                    } else {
                        // Subtle empty-month tick
                        val tickHeight = 6.dp.toPx()
                        drawRoundRect(
                            color = emptySlotColor,
                            topLeft = Offset(centerX - barWidth / 2f, baselineY - tickHeight),
                            size = Size(barWidth, tickHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }
                }

                // 4. Trend spline connecting logged monthly points
                if (nodeOffsets.size >= 2) {
                    val spline = Path().apply {
                        moveTo(nodeOffsets.first().second.x, nodeOffsets.first().second.y)
                        for (i in 0 until nodeOffsets.lastIndex) {
                            val p0 = nodeOffsets[i].second
                            val p1 = nodeOffsets[i + 1].second
                            val midX = (p0.x + p1.x) / 2f
                            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        }
                    }
                    drawPath(
                        path = spline,
                        color = lineAccent,
                        style = Stroke(
                            width = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }

                // 5. Circular node markers on top of bars
                nodeOffsets.forEach { (pt, center) ->
                    val isActive = inspectedPoint?.index == pt.index
                    if (isActive) {
                        drawCircle(
                            color = lineAccent.copy(alpha = 0.24f),
                            radius = 9.dp.toPx(),
                            center = center,
                        )
                    }
                    drawCircle(
                        color = lineAccent,
                        radius = if (isActive) 5.5.dp.toPx() else 4.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = dotInnerColor,
                        radius = if (isActive) 2.2.dp.toPx() else 1.7.dp.toPx(),
                        center = center,
                    )
                }
            }
        }

        // Interactive & accessible X-axis month buttons aligned under each bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp, top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            trends.points.forEach { pt ->
                val isSelected = inspectedPoint?.index == pt.index
                val metricVal = if (isCycleMetric) pt.cycleLengthDays else pt.periodDurationDays
                val a11yLabel = if (metricVal != null) {
                    "${pt.fullMonthLabel}, $metricVal days"
                } else {
                    "${pt.fullMonthLabel}, no data"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            } else {
                                androidx.compose.ui.graphics.Color.Transparent
                            },
                        )
                        .clickable { inspectedIndex = pt.index }
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                        .semantics { contentDescription = a11yLabel }
                        .testTag("cycle_trend_month_${pt.monthKey}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = pt.shortMonthLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                        Text(
                            text = metricVal?.let { "${it}d" } ?: "—",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = if (metricVal != null) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Inspected Month Callout Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .testTag("cycle_trend_inspected_summary"),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            val active = inspectedPoint
            if (active == null) {
                Text(
                    text = stringResource(R.string.calendar_duration_tap_prompt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            } else {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = active.cycleStartDate?.let { "${active.fullMonthLabel} · $it" }
                                ?: active.fullMonthLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (active.cycleLengthDays != null && trends.averageCycleLengthDays != null) {
                            val diff = active.cycleLengthDays - trends.averageCycleLengthDays
                            val deltaStr = when {
                                diff > 0 -> "+${diff}d vs avg"
                                diff < 0 -> "${diff}d vs avg"
                                else -> "On avg"
                            }
                            Text(
                                text = deltaStr,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active.isOutlier) extended.periodMarker else extended.wellnessTeal,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val cyclePart = active.cycleLengthDays?.let {
                        stringResource(R.string.calendar_duration_inspected_cycle, it)
                    } ?: stringResource(R.string.calendar_duration_inspected_cycle_none)
                    val periodPart = active.periodDurationDays?.let {
                        stringResource(R.string.calendar_duration_inspected_period, it)
                    } ?: stringResource(R.string.calendar_duration_inspected_period_none)
                    Text(
                        text = "$cyclePart · $periodPart",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        if (trends.minCycleLengthDays != null && trends.maxCycleLengthDays != null && trends.validCyclesCount >= 2) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPillBadge(
                    text = stringResource(
                        R.string.calendar_duration_range_badge,
                        trends.minCycleLengthDays,
                        trends.maxCycleLengthDays,
                    ),
                    containerColor = extended.wellnessContainer,
                    contentColor = extended.onWellnessContainer,
                    icon = null,
                    modifier = Modifier.testTag("cycle_trend_range_badge"),
                )
                StatusPillBadge(
                    text = stringResource(
                        R.string.calendar_duration_count_badge,
                        trends.validCyclesCount,
                    ),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    icon = null,
                    modifier = Modifier.testTag("cycle_trend_count_badge"),
                )
            }
        }
    }
}
