package com.example.features.insights

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.SymptomCorrelationInsight
import com.example.domain.SymptomTrendPoint
import com.example.domain.ThreeMonthSymptomTrendsModel
import com.example.domain.model.SymptomCategory
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SymptomTrendsChartCard(
    trends: ThreeMonthSymptomTrendsModel,
    onSelectCategory: (SymptomCategory?) -> Unit,
    onSelectCompareCategory: (SymptomCategory?) -> Unit = {},
    onSelectComparisonPair: (SymptomCategory, SymptomCategory) -> Unit = { _, _ -> },
    onLogSymptomsClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    var inspectedIndex by remember(
        trends.startIso,
        trends.endIso,
        trends.selectedCategory,
        trends.compareCategory,
        trends.defaultInspectedIndex,
    ) {
        mutableStateOf(trends.defaultInspectedIndex)
    }

    val loggedPoints = remember(trends.points) {
        trends.points.filter { it.averageIntensity != null || it.compareIntensity != null }
    }
    val inspectedPoint = remember(trends.points, inspectedIndex) {
        inspectedIndex?.let { idx -> trends.points.getOrNull(idx) }
            ?.takeIf { it.averageIntensity != null || it.compareIntensity != null }
            ?: loggedPoints.lastOrNull()
    }

    CalmSectionCard(modifier = modifier.testTag("symptom_trends_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.insights_trends_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.insights_trends_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPillBadge(
                text = stringResource(R.string.insights_trends_total_days, trends.loggedSymptomDays),
                containerColor = extended.lavenderCard,
                contentColor = extended.onLavenderCard,
                icon = Icons.AutoMirrored.Outlined.ShowChart,
                modifier = Modifier.testTag("symptom_trends_days_badge"),
            )
        }

        if (trends.availableCategories.isEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("symptom_trends_empty_state"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Insights,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.insights_trends_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.insights_trends_empty_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (onLogSymptomsClick != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = onLogSymptomsClick,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("symptom_trends_empty_cta"),
                        ) {
                            Text(stringResource(R.string.home_action_log_symptoms))
                        }
                    }
                }
            }
            return@CalmSectionCard
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Primary Category Filter Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            item(key = "all") {
                FilterChip(
                    selected = trends.selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text(stringResource(R.string.insights_trends_filter_all)) },
                    modifier = Modifier.testTag("trend_filter_all"),
                )
            }
            items(trends.availableCategories, key = { it.name }) { category ->
                FilterChip(
                    selected = trends.selectedCategory == category,
                    onClick = {
                        onSelectCategory(if (trends.selectedCategory == category) null else category)
                    },
                    label = { Text(category.label) },
                    modifier = Modifier.testTag("trend_filter_${category.name.lowercase()}"),
                )
            }
        }

        // Overlay Comparison Chips when 2+ categories exist
        if (trends.availableCategories.size >= 2) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(modifier = Modifier.testTag("trend_compare_section")) {
                Text(
                    text = stringResource(R.string.insights_trends_compare_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                val hasCrampsAndMood =
                    SymptomCategory.CRAMPS in trends.availableCategories &&
                        SymptomCategory.MOOD in trends.availableCategories
                val isCrampsMoodPairActive =
                    (trends.selectedCategory == SymptomCategory.CRAMPS && trends.compareCategory == SymptomCategory.MOOD) ||
                        (trends.selectedCategory == SymptomCategory.MOOD && trends.compareCategory == SymptomCategory.CRAMPS)

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    if (hasCrampsAndMood) {
                        item(key = "preset_cramps_mood") {
                            FilterChip(
                                selected = isCrampsMoodPairActive,
                                onClick = {
                                    onSelectComparisonPair(SymptomCategory.CRAMPS, SymptomCategory.MOOD)
                                },
                                label = {
                                    Text(stringResource(R.string.insights_trends_compare_preset_cramps_mood))
                                },
                                modifier = Modifier.testTag("trend_compare_preset_cramps_mood"),
                            )
                        }
                    }
                    item(key = "compare_none") {
                        FilterChip(
                            selected = trends.compareCategory == null,
                            onClick = { onSelectCompareCategory(null) },
                            label = { Text(stringResource(R.string.insights_trends_compare_none)) },
                            modifier = Modifier.testTag("trend_compare_none"),
                        )
                    }
                    items(
                        items = trends.availableCategories.filter { it != trends.selectedCategory },
                        key = { "cmp_${it.name}" },
                    ) { category ->
                        FilterChip(
                            selected = trends.compareCategory == category,
                            onClick = {
                                onSelectCompareCategory(
                                    if (trends.compareCategory == category) null else category,
                                )
                            },
                            label = { Text("+ ${category.label}") },
                            modifier = Modifier.testTag("trend_compare_${category.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Legend
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LegendItem(
                label = if (trends.selectedCategory != null && trends.compareCategory != null) {
                    trends.selectedCategory.label
                } else {
                    stringResource(R.string.insights_trends_legend_intensity)
                },
                dotColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("trend_legend_primary"),
            )
            if (trends.compareCategory != null) {
                LegendItem(
                    label = "${trends.compareCategory.label} (dashed)",
                    dotColor = extended.wellnessTeal,
                    modifier = Modifier.testTag("trend_legend_compare"),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 14.dp, height = 10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(extended.periodContainer),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.insights_trends_legend_period),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 2.dp, height = 10.dp)
                        .background(MaterialTheme.colorScheme.outline),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.insights_trends_legend_month),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Chart Canvas + Y-Axis
        val chartLineColor = MaterialTheme.colorScheme.primary
        val compareLineColor = extended.wellnessTeal
        val chartPointInnerColor = MaterialTheme.colorScheme.surface
        val chartGridColor = MaterialTheme.colorScheme.outlineVariant
        val chartMonthDividerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        val periodBandColor = extended.periodMarker.copy(alpha = 0.16f)
        val periodFooterColor = extended.periodMarker.copy(alpha = 0.78f)
        val chartDescription = buildString {
            append("Three-month symptom intensity chart from ${trends.startIso} to ${trends.endIso} showing ${trends.loggedSymptomDays} symptom days")
            if (trends.selectedCategory != null && trends.compareCategory != null) {
                append(", comparing ${trends.selectedCategory.label} against ${trends.compareCategory.label}")
            }
            append(".")
        }

        val primaryPoints = remember(trends.points) {
            trends.points.filter { it.averageIntensity != null }
        }
        val comparePoints = remember(trends.points, trends.compareCategory) {
            if (trends.compareCategory != null) {
                trends.points.filter { it.compareIntensity != null }
            } else {
                emptyList()
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(184.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Y-Axis Scale Labels (10, 5, 1)
            Column(
                modifier = Modifier
                    .width(24.dp)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text("10", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("5", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("1", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("symptom_trends_chart_canvas")
                        .semantics { contentDescription = chartDescription }
                        .pointerInput(trends.points, loggedPoints) {
                            fun pickNearestLogged(touchX: Float) {
                                if (trends.points.isEmpty() || loggedPoints.isEmpty()) return
                                val slotWidth = size.width.toFloat() / trends.points.size.toFloat()
                                val nearest = loggedPoints.minByOrNull { pt ->
                                    val ptX = (pt.index + 0.5f) * slotWidth
                                    abs(ptX - touchX)
                                }
                                if (nearest != null) {
                                    inspectedIndex = nearest.index
                                }
                            }
                            detectTapGestures { offset ->
                                pickNearestLogged(offset.x)
                            }
                        }
                        .pointerInput(trends.points, loggedPoints) {
                            fun pickNearestLogged(touchX: Float) {
                                if (trends.points.isEmpty() || loggedPoints.isEmpty()) return
                                val slotWidth = size.width.toFloat() / trends.points.size.toFloat()
                                val nearest = loggedPoints.minByOrNull { pt ->
                                    val ptX = (pt.index + 0.5f) * slotWidth
                                    abs(ptX - touchX)
                                }
                                if (nearest != null) {
                                    inspectedIndex = nearest.index
                                }
                            }
                            detectHorizontalDragGestures { change, _ ->
                                pickNearestLogged(change.position.x)
                            }
                        },
                ) {
                    val totalPoints = trends.points.size
                    if (totalPoints == 0) return@Canvas

                    val topPad = 10.dp.toPx()
                    val bottomPad = 10.dp.toPx()
                    val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val slotWidth = size.width / totalPoints.toFloat()

                    fun yForIntensity(value: Float): Float {
                        val clamped = value.coerceIn(0f, 10f)
                        return topPad + (1f - clamped / 10f) * plotHeight
                    }

                    // 1. Logged period day vertical shading bands + bottom accent bar
                    val footerBarHeight = 3.dp.toPx()
                    trends.points.forEach { pt ->
                        if (pt.isPeriodDay) {
                            val leftX = pt.index * slotWidth
                            drawRect(
                                color = periodBandColor,
                                topLeft = Offset(leftX, topPad),
                                size = Size(slotWidth.coerceAtLeast(2f), plotHeight),
                            )
                            drawRect(
                                color = periodFooterColor,
                                topLeft = Offset(leftX, size.height - footerBarHeight),
                                size = Size(slotWidth.coerceAtLeast(2f), footerBarHeight),
                            )
                        }
                    }

                    // 2. Horizontal Y-axis guide lines (1, 5, 10)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    listOf(1f, 5f, 10f).forEach { level ->
                        val y = yForIntensity(level)
                        drawLine(
                            color = chartGridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (level == 1f) null else dashEffect,
                        )
                    }

                    // 3. Month boundary vertical lines
                    trends.months.forEachIndexed { idx, seg ->
                        if (idx > 0 && seg.startIndex > 0) {
                            val divX = seg.startIndex * slotWidth
                            drawLine(
                                color = chartMonthDividerColor,
                                start = Offset(divX, topPad),
                                end = Offset(divX, size.height - bottomPad),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                            )
                        }
                    }

                    // 4. Primary symptom intensity curve + gradient area fill
                    val offsets = primaryPoints.map { pt ->
                        val x = (pt.index + 0.5f) * slotWidth
                        val y = yForIntensity(pt.averageIntensity ?: 5f)
                        pt to Offset(x, y)
                    }

                    if (offsets.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(offsets.first().second.x, offsets.first().second.y)
                            for (i in 0 until offsets.lastIndex) {
                                val p0 = offsets[i].second
                                val p1 = offsets[i + 1].second
                                val midX = (p0.x + p1.x) / 2f
                                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(offsets.last().second.x, topPad + plotHeight)
                            lineTo(offsets.first().second.x, topPad + plotHeight)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    chartLineColor.copy(alpha = if (comparePoints.isNotEmpty()) 0.16f else 0.24f),
                                    chartLineColor.copy(alpha = 0.02f),
                                ),
                                startY = topPad,
                                endY = topPad + plotHeight,
                            ),
                        )

                        drawPath(
                            path = linePath,
                            color = chartLineColor,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }

                    // 5. Comparison overlay curve (dashed Calm Teal line)
                    val compareOffsets = comparePoints.map { pt ->
                        val x = (pt.index + 0.5f) * slotWidth
                        val y = yForIntensity(pt.compareIntensity ?: 5f)
                        pt to Offset(x, y)
                    }

                    if (compareOffsets.size >= 2) {
                        val comparePath = Path().apply {
                            moveTo(compareOffsets.first().second.x, compareOffsets.first().second.y)
                            for (i in 0 until compareOffsets.lastIndex) {
                                val p0 = compareOffsets[i].second
                                val p1 = compareOffsets[i + 1].second
                                val midX = (p0.x + p1.x) / 2f
                                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            }
                        }

                        drawPath(
                            path = comparePath,
                            color = compareLineColor,
                            style = Stroke(
                                width = 2.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f),
                            ),
                        )
                    }

                    // 6. Active crosshair + primary data point markers
                    val activePoint = inspectedPoint
                    if (activePoint != null) {
                        val activeX = (activePoint.index + 0.5f) * slotWidth
                        drawLine(
                            color = chartLineColor.copy(alpha = 0.42f),
                            start = Offset(activeX, topPad),
                            end = Offset(activeX, topPad + plotHeight),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }

                    offsets.forEach { (pt, center) ->
                        val isActive = activePoint?.index == pt.index
                        if (isActive) {
                            drawCircle(
                                color = chartLineColor.copy(alpha = 0.20f),
                                radius = 9.dp.toPx(),
                                center = center,
                            )
                        }
                        drawCircle(
                            color = chartLineColor,
                            radius = if (isActive) 5.5.dp.toPx() else 4.dp.toPx(),
                            center = center,
                        )
                        drawCircle(
                            color = chartPointInnerColor,
                            radius = if (isActive) 2.2.dp.toPx() else 1.7.dp.toPx(),
                            center = center,
                        )
                    }

                    // 7. Comparison data point markers (hollow ring with teal stroke)
                    compareOffsets.forEach { (pt, center) ->
                        val isActive = activePoint?.index == pt.index
                        if (isActive) {
                            drawCircle(
                                color = compareLineColor.copy(alpha = 0.22f),
                                radius = 9.dp.toPx(),
                                center = center,
                            )
                        }
                        drawCircle(
                            color = compareLineColor,
                            radius = if (isActive) 5.2.dp.toPx() else 3.8.dp.toPx(),
                            center = center,
                        )
                        drawCircle(
                            color = chartPointInnerColor,
                            radius = if (isActive) 2.4.dp.toPx() else 1.8.dp.toPx(),
                            center = center,
                        )
                    }
                }
            }
        }

        // X-Axis 3-Month Labels aligned with day counts
        if (trends.months.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 30.dp, top = 4.dp),
            ) {
                trends.months.forEach { seg ->
                    Text(
                        text = "${seg.shortLabel} (${seg.symptomDaysCount}d)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(seg.dayCount.coerceAtLeast(1).toFloat())
                            .testTag("trend_month_label_${seg.shortLabel.lowercase()}"),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Selected / Inspected Day Callout
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .testTag("trend_inspected_callout"),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            if (inspectedPoint == null) {
                Text(
                    text = stringResource(R.string.insights_trends_tap_prompt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            } else {
                InspectedDayCalloutContent(
                    point = inspectedPoint,
                    primaryCategory = trends.selectedCategory,
                    compareCategory = trends.compareCategory,
                )
            }
        }

        trends.correlationInsight?.let { insight ->
            Spacer(modifier = Modifier.height(10.dp))
            CorrelationInsightCard(insight = insight)
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Cycle Alignment Summary Pills
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusPillBadge(
                text = stringResource(R.string.insights_trends_period_overlap, trends.periodWindowSymptomDays),
                containerColor = extended.periodContainer,
                contentColor = extended.onPeriodContainer,
                icon = null,
                modifier = Modifier.testTag("trend_period_overlap_badge"),
            )
            StatusPillBadge(
                text = stringResource(R.string.insights_trends_pre_period_overlap, trends.prePeriodSymptomDays),
                containerColor = extended.wellnessContainer,
                contentColor = extended.onWellnessContainer,
                icon = null,
                modifier = Modifier.testTag("trend_pre_period_overlap_badge"),
            )
        }
    }
}

@Composable
private fun CorrelationInsightCard(insight: SymptomCorrelationInsight) {
    val extended = CycleCareThemeExtras.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("trend_correlation_card"),
        shape = MaterialTheme.shapes.medium,
        color = extended.lavenderCard.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = stringResource(R.string.insights_trends_correlation_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = extended.onLavenderCard,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = insight.summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun LegendItem(
    label: String,
    dotColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InspectedDayCalloutContent(
    point: SymptomTrendPoint,
    primaryCategory: SymptomCategory? = null,
    compareCategory: SymptomCategory? = null,
) {
    val extended = CycleCareThemeExtras.colors
    val intensityFormatted = point.averageIntensity?.let {
        String.format(Locale.US, "%.1f / 10", it)
    } ?: "—"
    val compareFormatted = point.compareIntensity?.let {
        String.format(Locale.US, "%.1f / 10", it)
    } ?: "—"
    val categoryNames = point.categories.joinToString(", ") { it.label }
    val cycleContext = buildList {
        point.cycleDay?.let { add("Cycle Day $it") }
        if (point.isPeriodDay) add("Period day")
        else if (point.isPrePeriodWindow) add("1–5d pre-period")
    }.joinToString(" · ")

    Column(modifier = Modifier.padding(12.dp)) {
        if (compareCategory != null) {
            Text(
                text = if (cycleContext.isNotEmpty()) "${point.isoDate} · $cycleContext" else point.isoDate,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (point.isPeriodDay) extended.periodMarker else MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "${primaryCategory?.label ?: "Primary"}: $intensityFormatted",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${compareCategory.label}: $compareFormatted",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = extended.wellnessTeal,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (cycleContext.isNotEmpty()) "${point.isoDate} · $cycleContext" else point.isoDate,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (point.isPeriodDay) extended.periodMarker else MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = intensityFormatted,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (categoryNames.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = categoryNames,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
