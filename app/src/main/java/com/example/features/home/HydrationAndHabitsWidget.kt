package com.example.features.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.Icecream
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SmokeFree
import androidx.compose.material.icons.outlined.SmokingRooms
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.DailyHabitCounterType
import com.example.domain.model.SmokingStatus
import com.example.infrastructure.database.DailyHabitLogEntity
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras

private const val GLASS_SIZE_ML = 250

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HydrationTrackerWidgetCard(
    habitLog: DailyHabitLogEntity,
    onAdjustHydrationMl: (Int) -> Unit,
    onSetHydrationMl: (Int) -> Unit,
    onSetWaterGoalMl: (Int) -> Unit,
    onAdjustSteps: (Int) -> Unit = {},
    onSetSteps: (Int) -> Unit = {},
    onAdjustRunningMinutes: (Int) -> Unit = {},
    onAdjustHabitCounter: (DailyHabitCounterType, Int) -> Unit = { _, _ -> },
    smokingStatus: SmokingStatus = SmokingStatus.UNSPECIFIED,
    onSelectSmokingStatus: (SmokingStatus) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val goalMl = habitLog.waterGoalMl.coerceIn(1000, 4000)
    val totalGlassesTarget = (goalMl / GLASS_SIZE_ML).coerceIn(4, 12)
    val glassesFilled = (habitLog.waterMl / GLASS_SIZE_ML).coerceAtLeast(0)
    val rawProgress = (habitLog.waterMl.toFloat() / goalMl.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 320),
        label = "hydration_ring_progress",
    )
    val goalReached = habitLog.waterMl >= goalMl

    CalmSectionCard(
        modifier = modifier.testTag("home_hydration_widget_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.WaterDrop,
                    contentDescription = null,
                    tint = extended.wellnessTeal,
                )
                Text(
                    text = stringResource(R.string.hydration_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            AssistChip(
                onClick = {
                    val goalOptions = listOf(1500, 2000, 2500, 3000)
                    val nextIdx = (goalOptions.indexOf(goalMl) + 1) % goalOptions.size
                    onSetWaterGoalMl(goalOptions[nextIdx])
                },
                label = { Text(stringResource(R.string.hydration_goal_chip, goalMl)) },
                modifier = Modifier.testTag("hydration_goal_chip"),
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.hydration_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Animated circular hydration gauge
            val trackColor = extended.wellnessContainer
            val arcColor = extended.wellnessTeal
            Box(
                modifier = Modifier.size(84.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(84.dp)) {
                    val strokePx = 9.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = arcColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${(rawProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = extended.wellnessTeal,
                    )
                    Text(
                        text = "${glassesFilled}g",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {}
                    .testTag("hydration_progress_text"),
            ) {
                Text(
                    text = stringResource(R.string.hydration_glasses_progress, glassesFilled, totalGlassesTarget),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.hydration_ml_progress, habitLog.waterMl, goalMl),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (goalReached) {
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusPillBadge(
                        text = stringResource(R.string.hydration_goal_reached),
                        containerColor = extended.wellnessContainer,
                        contentColor = extended.onWellnessContainer,
                        icon = Icons.Outlined.CheckCircle,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Interactive one-tap glass dots (up to 8 visible quick-set droplets)
        val displayGlasses = totalGlassesTarget.coerceAtMost(8)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (index in 1..displayGlasses) {
                val filled = glassesFilled >= index
                val targetMl = index * GLASS_SIZE_ML
                val glassDesc = stringResource(R.string.hydration_glass_cd, index, targetMl)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            val nextMl = if (glassesFilled == index && habitLog.waterMl == targetMl) {
                                (index - 1) * GLASS_SIZE_ML
                            } else {
                                targetMl
                            }
                            onSetHydrationMl(nextMl)
                        }
                        .semantics { contentDescription = glassDesc }
                        .testTag("hydration_glass_$index"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (filled) extended.wellnessTeal else extended.wellnessContainer.copy(alpha = 0.7f),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalDrink,
                            contentDescription = null,
                            tint = if (filled) MaterialTheme.colorScheme.onTertiary else extended.wellnessTeal,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Simple one-tap hydration buttons
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { onAdjustHydrationMl(GLASS_SIZE_ML) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = extended.wellnessTeal,
                    contentColor = MaterialTheme.colorScheme.onTertiary,
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("hydration_add_glass_button"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.hydration_add_glass))
            }

            FilledTonalButton(
                onClick = { onAdjustHydrationMl(500) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("hydration_add_bottle_button"),
            ) {
                Text(stringResource(R.string.hydration_add_bottle))
            }

            OutlinedButton(
                onClick = { onAdjustHydrationMl(-GLASS_SIZE_ML) },
                enabled = habitLog.waterMl > 0,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("hydration_undo_button"),
            ) {
                Text(stringResource(R.string.hydration_undo))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(14.dp))

        // Embedded Daily Habits Quick-Log (step count input, running toggle, junk food & conditional smoking)
        HydrationEmbeddedDailyHabitsSection(
            habitLog = habitLog,
            smokingStatus = smokingStatus,
            onSelectSmokingStatus = onSelectSmokingStatus,
            onAdjustSteps = onAdjustSteps,
            onSetSteps = onSetSteps,
            onAdjustRunningMinutes = onAdjustRunningMinutes,
            onAdjustHabitCounter = onAdjustHabitCounter,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HydrationEmbeddedDailyHabitsSection(
    habitLog: DailyHabitLogEntity,
    smokingStatus: SmokingStatus,
    onSelectSmokingStatus: (SmokingStatus) -> Unit,
    onAdjustSteps: (Int) -> Unit,
    onSetSteps: (Int) -> Unit,
    onAdjustRunningMinutes: (Int) -> Unit,
    onAdjustHabitCounter: (DailyHabitCounterType, Int) -> Unit,
) {
    val extended = CycleCareThemeExtras.colors
    var stepsInput by remember {
        mutableStateOf(habitLog.walkingSteps.takeIf { it > 0 }?.toString().orEmpty())
    }
    LaunchedEffect(habitLog.walkingSteps) {
        val formatted = habitLog.walkingSteps.takeIf { it > 0 }?.toString().orEmpty()
        if (stepsInput != formatted) {
            stepsInput = formatted
        }
    }

    val applyStepsInput = {
        val parsed = stepsInput.toIntOrNull()?.coerceIn(0, 50_000) ?: 0
        onSetSteps(parsed)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hydration_daily_habits_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.hydration_habits_section_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        // 1. Step count input + quick +1k button
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.DirectionsWalk,
                            contentDescription = null,
                            tint = extended.wellnessTeal,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.hydration_habits_steps_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    Text(
                        text = stringResource(R.string.habits_steps_value, habitLog.walkingSteps),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = extended.wellnessTeal,
                        modifier = Modifier.testTag("hydration_habit_steps_value"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = stepsInput,
                        onValueChange = { raw ->
                            if (raw.all { it.isDigit() } && raw.length <= 5) {
                                stepsInput = raw
                            }
                        },
                        placeholder = { Text(stringResource(R.string.hydration_habits_steps_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { applyStepsInput() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hydration_habit_steps_input"),
                    )
                    FilledTonalButton(
                        onClick = applyStepsInput,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("hydration_habit_steps_set_button"),
                    ) {
                        Text(stringResource(R.string.hydration_habits_steps_set))
                    }
                    OutlinedButton(
                        onClick = { onAdjustSteps(1000) },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("hydration_habit_steps_add_1k"),
                    ) {
                        Text(stringResource(R.string.hydration_habits_steps_add_1k))
                    }
                }
            }
        }

        // 2. Running toggle + duration controls
        val hasRunToday = habitLog.runningMinutes > 0
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (hasRunToday) {
                extended.wellnessContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.DirectionsRun,
                            contentDescription = null,
                            tint = if (hasRunToday) extended.wellnessTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.hydration_habits_running_label),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.habits_run_value, habitLog.runningMinutes),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasRunToday) extended.onWellnessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("hydration_habit_running_value"),
                                )
                            }
                            Text(
                                text = stringResource(R.string.hydration_habits_running_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val runningToggleCd = stringResource(R.string.hydration_habits_running_toggle_cd)
                    Switch(
                        checked = hasRunToday,
                        onCheckedChange = { checked ->
                            if (checked && habitLog.runningMinutes == 0) {
                                onAdjustRunningMinutes(20)
                            } else if (!checked && habitLog.runningMinutes > 0) {
                                onAdjustRunningMinutes(-habitLog.runningMinutes)
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = runningToggleCd }
                            .testTag("hydration_habit_running_toggle"),
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SmallQuickActionButton(
                        label = stringResource(R.string.hydration_habits_run_add_15),
                        onClick = { onAdjustRunningMinutes(15) },
                        testTag = "hydration_habit_run_add_15",
                    )
                    if (hasRunToday) {
                        SmallQuickActionButton(
                            label = stringResource(R.string.hydration_habits_run_minus_15),
                            onClick = { onAdjustRunningMinutes(-15) },
                            testTag = "hydration_habit_run_minus_15",
                        )
                    }
                }
            }
        }

        // 3. Junk food consumption toggle + counter
        val hasJunkToday = habitLog.junkFoodCount > 0
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (hasJunkToday) {
                extended.lavenderCard.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fastfood,
                            contentDescription = null,
                            tint = if (hasJunkToday) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.hydration_habits_junk_label),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.hydration_habits_junk_count, habitLog.junkFoodCount),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasJunkToday) extended.onLavenderCard else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("hydration_habit_junk_value"),
                                )
                            }
                            Text(
                                text = stringResource(R.string.hydration_habits_junk_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val junkToggleCd = stringResource(R.string.hydration_habits_junk_toggle_cd)
                    Switch(
                        checked = hasJunkToday,
                        onCheckedChange = { checked ->
                            if (checked && habitLog.junkFoodCount == 0) {
                                onAdjustHabitCounter(DailyHabitCounterType.JUNK_FOOD, 1)
                            } else if (!checked && habitLog.junkFoodCount > 0) {
                                onAdjustHabitCounter(DailyHabitCounterType.JUNK_FOOD, -habitLog.junkFoodCount)
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = junkToggleCd }
                            .testTag("hydration_habit_junk_toggle"),
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SmallQuickActionButton(
                        label = stringResource(R.string.hydration_habits_junk_add),
                        onClick = { onAdjustHabitCounter(DailyHabitCounterType.JUNK_FOOD, 1) },
                        testTag = "hydration_habit_junk_add",
                    )
                    if (hasJunkToday) {
                        SmallQuickActionButton(
                            label = stringResource(R.string.habits_counter_minus_one),
                            onClick = { onAdjustHabitCounter(DailyHabitCounterType.JUNK_FOOD, -1) },
                            testTag = "hydration_habit_junk_remove",
                        )
                    }
                }
            }
        }

        // 4. Conditional Smoking input (never shown if user selected Non-smoker)
        when (smokingStatus) {
            SmokingStatus.NON_SMOKER -> Unit
            SmokingStatus.UNSPECIFIED -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hydration_habit_smoking_prompt_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SmokingRooms,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.habits_smoking_prompt_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.habits_smoking_prompt_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onSelectSmokingStatus(SmokingStatus.NON_SMOKER) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("hydration_habit_smoking_no_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SmokeFree,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.habits_smoking_no_cta))
                            }
                            FilledTonalButton(
                                onClick = { onSelectSmokingStatus(SmokingStatus.SMOKER) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("hydration_habit_smoking_yes_button"),
                            ) {
                                Text(stringResource(R.string.habits_smoking_yes_cta))
                            }
                        }
                    }
                }
            }
            SmokingStatus.SMOKER -> {
                val hasSmokedToday = habitLog.smokingCount > 0
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (hasSmokedToday) {
                        extended.lavenderCard.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hydration_habit_smoking_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SmokingRooms,
                                    contentDescription = null,
                                    tint = if (hasSmokedToday) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.hydration_habits_smoking_label),
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = stringResource(R.string.hydration_habits_smoking_count, habitLog.smokingCount),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (hasSmokedToday) extended.onLavenderCard else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("hydration_habit_smoking_value"),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.hydration_habits_smoking_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            val smokingToggleCd = stringResource(R.string.hydration_habits_smoking_toggle_cd)
                            Switch(
                                checked = hasSmokedToday,
                                onCheckedChange = { checked ->
                                    if (checked && habitLog.smokingCount == 0) {
                                        onAdjustHabitCounter(DailyHabitCounterType.SMOKING, 1)
                                    } else if (!checked && habitLog.smokingCount > 0) {
                                        onAdjustHabitCounter(DailyHabitCounterType.SMOKING, -habitLog.smokingCount)
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .semantics { contentDescription = smokingToggleCd }
                                    .testTag("hydration_habit_smoking_toggle"),
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SmallQuickActionButton(
                                label = stringResource(R.string.habits_smoking_add_one),
                                onClick = { onAdjustHabitCounter(DailyHabitCounterType.SMOKING, 1) },
                                testTag = "hydration_habit_smoking_add",
                            )
                            if (hasSmokedToday) {
                                SmallQuickActionButton(
                                    label = stringResource(R.string.habits_counter_minus_one),
                                    onClick = { onAdjustHabitCounter(DailyHabitCounterType.SMOKING, -1) },
                                    testTag = "hydration_habit_smoking_remove",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodFriendlyHabitsCard(
    habitLog: DailyHabitLogEntity,
    onAdjustSteps: (Int) -> Unit,
    onSetSteps: (Int) -> Unit,
    onAdjustRunningMinutes: (Int) -> Unit,
    onAdjustStretchingMinutes: (Int) -> Unit,
    onAdjustHabitCounter: (DailyHabitCounterType, Int) -> Unit,
    smokingStatus: SmokingStatus = SmokingStatus.UNSPECIFIED,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    var showStepsDialog by remember { mutableStateOf(false) }

    if (showStepsDialog) {
        var stepsText by remember(habitLog.walkingSteps) {
            mutableStateOf(habitLog.walkingSteps.takeIf { it > 0 }?.toString() ?: "")
        }
        AlertDialog(
            onDismissRequest = { showStepsDialog = false },
            title = { Text(stringResource(R.string.habits_steps_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 5) {
                            stepsText = input
                        }
                    },
                    label = { Text(stringResource(R.string.habits_steps_dialog_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_steps_dialog_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = stepsText.toIntOrNull() ?: 0
                        onSetSteps(parsed)
                        showStepsDialog = false
                    },
                    modifier = Modifier.testTag("habit_steps_dialog_confirm"),
                ) {
                    Text(stringResource(R.string.habits_action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showStepsDialog = false }) {
                    Text(stringResource(R.string.habits_action_cancel))
                }
            },
        )
    }

    CalmSectionCard(modifier = modifier.testTag("home_daily_habits_card")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Spa,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.habits_title),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.habits_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.habits_movement_section),
            style = MaterialTheme.typography.labelLarge,
            color = extended.wellnessTeal,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Walking steps tracker row
        MovementActivityRow(
            icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
            title = stringResource(R.string.habits_steps_label),
            valueText = stringResource(R.string.habits_steps_value, habitLog.walkingSteps),
            valueTag = "habit_steps_value",
            actions = {
                SmallQuickActionButton(
                    label = stringResource(R.string.habits_steps_add_1000),
                    onClick = { onAdjustSteps(1000) },
                    testTag = "habit_steps_add_1k",
                )
                SmallQuickActionButton(
                    label = stringResource(R.string.habits_steps_add_2500),
                    onClick = { onAdjustSteps(2500) },
                    testTag = "habit_steps_add_2500",
                )
                SmallQuickActionButton(
                    label = stringResource(R.string.habits_steps_custom),
                    onClick = { showStepsDialog = true },
                    testTag = "habit_steps_custom_button",
                )
                if (habitLog.walkingSteps > 0) {
                    SmallUndoButton(
                        contentDescription = stringResource(R.string.habits_steps_undo_cd),
                        onClick = { onAdjustSteps(-1000) },
                        testTag = "habit_steps_undo",
                    )
                }
            },
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(10.dp))

        // Running / cardio tracker row
        MovementActivityRow(
            icon = Icons.AutoMirrored.Outlined.DirectionsRun,
            title = stringResource(R.string.habits_run_label),
            valueText = stringResource(R.string.habits_run_value, habitLog.runningMinutes),
            valueTag = "habit_run_value",
            actions = {
                SmallQuickActionButton(
                    label = stringResource(R.string.habits_run_add_15),
                    onClick = { onAdjustRunningMinutes(15) },
                    testTag = "habit_run_add_15",
                )
                SmallQuickActionButton(
                    label = stringResource(R.string.habits_run_add_30),
                    onClick = { onAdjustRunningMinutes(30) },
                    testTag = "habit_run_add_30",
                )
                if (habitLog.runningMinutes > 0) {
                    SmallUndoButton(
                        contentDescription = stringResource(R.string.habits_run_undo_cd),
                        onClick = { onAdjustRunningMinutes(-15) },
                        testTag = "habit_run_undo",
                    )
                }
            },
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Additional period-supportive healthy habits
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HabitCounterPill(
                icon = Icons.Outlined.SelfImprovement,
                label = stringResource(R.string.habits_stretch_label, habitLog.stretchingMinutes),
                addLabel = stringResource(R.string.habits_stretch_add_10m),
                countPositive = habitLog.stretchingMinutes > 0,
                containerColor = extended.wellnessContainer,
                contentColor = extended.onWellnessContainer,
                onIncrement = { onAdjustStretchingMinutes(10) },
                onDecrement = { onAdjustStretchingMinutes(-10) },
                addTag = "habit_stretch_add",
                undoTag = "habit_stretch_undo",
            )
            HabitCounterPill(
                icon = Icons.Outlined.Spa,
                label = stringResource(R.string.habits_tea_pill_label, habitLog.herbalTeaCount),
                addLabel = stringResource(R.string.habits_counter_plus_one),
                countPositive = habitLog.herbalTeaCount > 0,
                containerColor = extended.wellnessContainer,
                contentColor = extended.onWellnessContainer,
                onIncrement = { onAdjustHabitCounter(DailyHabitCounterType.HERBAL_TEA, 1) },
                onDecrement = { onAdjustHabitCounter(DailyHabitCounterType.HERBAL_TEA, -1) },
                addTag = "habit_tea_add",
                undoTag = "habit_tea_undo",
            )
            HabitCounterPill(
                icon = Icons.Outlined.Restaurant,
                label = stringResource(R.string.habits_balanced_meal_pill_label, habitLog.balancedMealsCount),
                addLabel = stringResource(R.string.habits_counter_plus_one),
                countPositive = habitLog.balancedMealsCount > 0,
                containerColor = extended.wellnessContainer,
                contentColor = extended.onWellnessContainer,
                onIncrement = { onAdjustHabitCounter(DailyHabitCounterType.BALANCED_MEAL, 1) },
                onDecrement = { onAdjustHabitCounter(DailyHabitCounterType.BALANCED_MEAL, -1) },
                addTag = "habit_meal_add",
                undoTag = "habit_meal_undo",
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.habits_triggers_section),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.habits_triggers_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HabitCounterPill(
                icon = Icons.Outlined.Fastfood,
                label = stringResource(R.string.habits_junk_pill_label, habitLog.junkFoodCount),
                addLabel = stringResource(R.string.habits_counter_plus_one),
                countPositive = habitLog.junkFoodCount > 0,
                containerColor = extended.lavenderCard,
                contentColor = extended.onLavenderCard,
                onIncrement = { onAdjustHabitCounter(DailyHabitCounterType.JUNK_FOOD, 1) },
                onDecrement = { onAdjustHabitCounter(DailyHabitCounterType.JUNK_FOOD, -1) },
                addTag = "habit_junk_add",
                undoTag = "habit_junk_undo",
            )
            HabitCounterPill(
                icon = Icons.Outlined.Icecream,
                label = stringResource(R.string.habits_sugar_pill_label, habitLog.highSugarCount),
                addLabel = stringResource(R.string.habits_counter_plus_one),
                countPositive = habitLog.highSugarCount > 0,
                containerColor = extended.lavenderCard,
                contentColor = extended.onLavenderCard,
                onIncrement = { onAdjustHabitCounter(DailyHabitCounterType.HIGH_SUGAR, 1) },
                onDecrement = { onAdjustHabitCounter(DailyHabitCounterType.HIGH_SUGAR, -1) },
                addTag = "habit_sugar_add",
                undoTag = "habit_sugar_undo",
            )
            HabitCounterPill(
                icon = Icons.Outlined.Coffee,
                label = stringResource(R.string.habits_caffeine_pill_label, habitLog.caffeineCount),
                addLabel = stringResource(R.string.habits_counter_plus_one),
                countPositive = habitLog.caffeineCount > 0,
                containerColor = extended.lavenderCard,
                contentColor = extended.onLavenderCard,
                onIncrement = { onAdjustHabitCounter(DailyHabitCounterType.CAFFEINE, 1) },
                onDecrement = { onAdjustHabitCounter(DailyHabitCounterType.CAFFEINE, -1) },
                addTag = "habit_caffeine_add",
                undoTag = "habit_caffeine_undo",
            )
            if (smokingStatus == SmokingStatus.SMOKER) {
                HabitCounterPill(
                    icon = Icons.Outlined.SmokingRooms,
                    label = stringResource(R.string.habits_smoking_pill_label, habitLog.smokingCount),
                    addLabel = stringResource(R.string.habits_counter_plus_one),
                    countPositive = habitLog.smokingCount > 0,
                    containerColor = extended.lavenderCard,
                    contentColor = extended.onLavenderCard,
                    onIncrement = { onAdjustHabitCounter(DailyHabitCounterType.SMOKING, 1) },
                    onDecrement = { onAdjustHabitCounter(DailyHabitCounterType.SMOKING, -1) },
                    addTag = "habit_smoking_add",
                    undoTag = "habit_smoking_undo",
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = buildDailyHabitSummaryNote(habitLog, smokingStatus),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("home_habits_summary_note"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovementActivityRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    valueTag: String,
    actions: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag(valueTag),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            actions()
        }
    }
}

@Composable
private fun SmallQuickActionButton(
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun SmallUndoButton(
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Icon(
            imageVector = Icons.Outlined.Remove,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun HabitCounterPill(
    icon: ImageVector,
    label: String,
    addLabel: String,
    countPositive: Boolean,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    addTag: String,
    undoTag: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (countPositive) containerColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            width = 1.dp,
            color = if (countPositive) contentColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (countPositive) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (countPositive) contentColor else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onIncrement)
                    .padding(vertical = 8.dp)
                    .testTag(addTag),
            )
            Text(
                text = addLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onIncrement)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
            )
            if (countPositive) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(undoTag),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = stringResource(R.string.habits_pill_decrease_cd, label),
                        tint = contentColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun buildDailyHabitSummaryNote(
    log: DailyHabitLogEntity,
    smokingStatus: SmokingStatus,
): String {
    val parts = mutableListOf<String>()
    if (log.waterMl > 0) parts += stringResource(R.string.habits_summary_part_water, log.waterMl)
    if (log.walkingSteps > 0) parts += stringResource(R.string.habits_summary_part_steps, log.walkingSteps)
    if (log.runningMinutes > 0) parts += stringResource(R.string.habits_summary_part_run, log.runningMinutes)
    if (log.stretchingMinutes > 0) parts += stringResource(R.string.habits_summary_part_stretch, log.stretchingMinutes)
    if (log.herbalTeaCount > 0) parts += stringResource(R.string.habits_summary_part_tea, log.herbalTeaCount)
    if (log.balancedMealsCount > 0) parts += stringResource(R.string.habits_summary_part_meal, log.balancedMealsCount)
    val triggers = mutableListOf<String>()
    if (log.junkFoodCount > 0) triggers += stringResource(R.string.habits_summary_trigger_junk, log.junkFoodCount)
    if (log.highSugarCount > 0) triggers += stringResource(R.string.habits_summary_trigger_sugar, log.highSugarCount)
    if (log.caffeineCount > 0) triggers += stringResource(R.string.habits_summary_trigger_caffeine, log.caffeineCount)
    if (smokingStatus != SmokingStatus.NON_SMOKER && log.smokingCount > 0) {
        triggers += stringResource(R.string.habits_summary_trigger_smoking, log.smokingCount)
    }

    return when {
        parts.isEmpty() && triggers.isEmpty() ->
            stringResource(R.string.habits_summary_empty)
        triggers.isEmpty() ->
            stringResource(R.string.habits_summary_supportive_only, parts.joinToString(" · "))
        parts.isEmpty() ->
            stringResource(R.string.habits_summary_triggers_only, triggers.joinToString(" · "))
        else ->
            stringResource(
                R.string.habits_summary_combined,
                parts.joinToString(" · "),
                triggers.joinToString(" · "),
            )
    }
}
