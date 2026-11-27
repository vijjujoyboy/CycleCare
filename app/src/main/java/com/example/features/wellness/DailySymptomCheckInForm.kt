package com.example.features.wellness

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.SentimentSatisfiedAlt
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.application.SymptomDraft
import com.example.domain.model.DailyEnergyLevel
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.PhysicalDiscomfortOption
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras
import kotlin.math.roundToInt

private fun DailyMoodOption.icon(): ImageVector = when (this) {
    DailyMoodOption.CALM -> Icons.Outlined.SentimentSatisfiedAlt
    DailyMoodOption.HAPPY -> Icons.Outlined.Mood
    DailyMoodOption.SENSITIVE -> Icons.Outlined.FavoriteBorder
    DailyMoodOption.TIRED -> Icons.Outlined.Bedtime
    DailyMoodOption.ANXIOUS -> Icons.Outlined.Waves
    DailyMoodOption.IRRITABLE -> Icons.Outlined.Psychology
    DailyMoodOption.LOW -> Icons.Outlined.NightsStay
}

private fun DailyEnergyLevel.icon(): ImageVector = when (this) {
    DailyEnergyLevel.DEPLETED -> Icons.Outlined.NightsStay
    DailyEnergyLevel.LOW -> Icons.Outlined.Bedtime
    DailyEnergyLevel.STEADY -> Icons.Outlined.BatteryChargingFull
    DailyEnergyLevel.ENERGIZED -> Icons.Outlined.Bolt
    DailyEnergyLevel.VIBRANT -> Icons.Outlined.WbSunny
}

private val physicalDiscomfortCategories = PhysicalDiscomfortOption.entries
    .map { it.symptomCategory }
    .toSet()

private val otherWellbeingCategories = SymptomCategory.entries
    .filter { it !in physicalDiscomfortCategories }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailySymptomCheckInForm(
    draft: SymptomDraft,
    tagPrefix: String,
    onSelectMood: (DailyMoodOption?) -> Unit,
    onSelectFlow: (DailyFlowLevel) -> Unit,
    onToggleCategory: (SymptomCategory) -> Unit,
    onUpdateSeverity: (Int) -> Unit,
    onUpdateNotes: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSelectEnergy: (DailyEnergyLevel?) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.symptom_mood_section_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DailyMoodOption.entries.forEach { mood ->
                val selected = draft.selectedMood == mood
                FilterChip(
                    selected = selected,
                    onClick = { onSelectMood(mood) },
                    leadingIcon = {
                        Icon(
                            imageVector = mood.icon(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = { Text(mood.label) },
                    modifier = Modifier.testTag("${tagPrefix}mood_chip_${mood.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.symptom_energy_section_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DailyEnergyLevel.entries.forEach { energy ->
                val selected = draft.selectedEnergy == energy
                FilterChip(
                    selected = selected,
                    onClick = { onSelectEnergy(energy) },
                    leadingIcon = {
                        Icon(
                            imageVector = energy.icon(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = { Text(energy.label) },
                    modifier = Modifier.testTag("${tagPrefix}energy_chip_${energy.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.symptom_flow_section_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DailyFlowLevel.entries.forEach { flow ->
                FilterChip(
                    selected = draft.flowLevel == flow,
                    onClick = { onSelectFlow(flow) },
                    leadingIcon = if (flow != DailyFlowLevel.NONE) {
                        {
                            Icon(
                                imageVector = Icons.Outlined.WaterDrop,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    label = { Text(flow.label) },
                    modifier = Modifier.testTag("${tagPrefix}flow_chip_${flow.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.symptom_discomfort_section_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PhysicalDiscomfortOption.entries.forEach { option ->
                val category = option.symptomCategory
                FilterChip(
                    selected = category in draft.selectedCategories,
                    onClick = { onToggleCategory(category) },
                    label = { Text(category.label) },
                    modifier = Modifier.testTag("${tagPrefix}chip_${category.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.symptom_severity_label, draft.severity),
            style = MaterialTheme.typography.titleSmall,
        )
        Slider(
            value = draft.severity.toFloat(),
            onValueChange = { onUpdateSeverity(it.roundToInt().coerceIn(1, 10)) },
            valueRange = 1f..10f,
            steps = 8,
            modifier = Modifier.testTag("${tagPrefix}severity_slider"),
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.symptom_other_section_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            otherWellbeingCategories.forEach { category ->
                FilterChip(
                    selected = category in draft.selectedCategories,
                    onClick = { onToggleCategory(category) },
                    label = { Text(category.label) },
                    modifier = Modifier.testTag("${tagPrefix}chip_${category.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = draft.notes,
            onValueChange = onUpdateNotes,
            label = { Text(stringResource(R.string.symptom_notes_label)) },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}notes_input"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyCheckInSummaryCard(
    checkIn: DailySymptomCheckInEntity,
    tagPrefix: String,
    onEdit: ((DailySymptomCheckInEntity) -> Unit)? = null,
    onDelete: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val moodLabel = checkIn.mood?.let {
        runCatching { DailyMoodOption.valueOf(it).label }.getOrDefault(it)
    }
    val energyLabel = checkIn.energyLevel?.let {
        runCatching { DailyEnergyLevel.valueOf(it).label }.getOrDefault(it)
    }
    val flow = runCatching { DailyFlowLevel.valueOf(checkIn.flowIntensity) }
        .getOrDefault(DailyFlowLevel.NONE)
    val tags = checkIn.discomfortTagsCsv
        .split(",")
        .mapNotNull { token ->
            val clean = token.trim()
            if (clean.isEmpty()) null
            else runCatching { SymptomCategory.valueOf(clean).label }.getOrDefault(clean)
        }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}checkin_summary_card"),
        shape = MaterialTheme.shapes.medium,
        color = extended.lavenderCard.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.symptom_checkin_saved_title, checkIn.date),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${tagPrefix}checkin_summary_title"),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onEdit != null) {
                        TextButton(
                            onClick = { onEdit(checkIn) },
                            modifier = Modifier.testTag("${tagPrefix}edit_checkin_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = " ${stringResource(R.string.symptom_checkin_edit)}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = { onDelete(checkIn.date) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${tagPrefix}delete_checkin_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.symptom_checkin_delete),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (moodLabel != null) {
                    StatusPillBadge(
                        text = "Mood: $moodLabel",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = Icons.Outlined.Mood,
                    )
                }
                if (energyLabel != null) {
                    StatusPillBadge(
                        text = "Energy: $energyLabel",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        icon = Icons.Outlined.Bolt,
                    )
                }
                if (flow != DailyFlowLevel.NONE) {
                    StatusPillBadge(
                        text = "Flow: ${flow.label}",
                        containerColor = extended.periodContainer,
                        contentColor = extended.onPeriodContainer,
                        icon = Icons.Outlined.WaterDrop,
                    )
                }
                if (checkIn.discomfortLevel > 0) {
                    StatusPillBadge(
                        text = "Discomfort: ${checkIn.discomfortLevel}/10",
                        containerColor = extended.wellnessContainer,
                        contentColor = extended.onWellnessContainer,
                        icon = null,
                    )
                }
            }

            if (tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Symptoms: ${tags.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            checkIn.notes?.let { note ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
