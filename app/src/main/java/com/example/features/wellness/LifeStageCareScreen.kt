package com.example.features.wellness

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.application.CycleCareUiState
import com.example.domain.CycleCalculator
import com.example.domain.model.CycleTrackingMode
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleCareSubScreenTopBar
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.SafetyEscalationBanner
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CycleCareThemeExtras
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LifeStageCareScreen(
    uiState: CycleCareUiState,
    onSelectTrackingMode: (CycleTrackingMode) -> Unit,
    onUpdatePregnancyDates: (lmpDateIso: String?, dueDateIso: String?) -> Unit,
    onSavePregnancyCheckIn: (
        date: String,
        gestationalWeek: Int?,
        fetalMovementCount: Int?,
        bloodPressureNote: String?,
        notes: String,
        warningSignFlagged: Boolean,
    ) -> Unit,
    onDeletePregnancyCheckIn: (String) -> Unit,
    onSavePerimenopauseLog: (
        date: String,
        hotFlashCount: Int,
        nightSweatsSeverity: Int,
        sleepDisruptionSeverity: Int,
        cycleShiftNote: String?,
        notes: String?,
    ) -> Unit,
    onDeletePerimenopauseLog: (String) -> Unit,
    onOpenFertilityLogs: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    var lmpInput by remember(uiState.pregnancyLmpDate) { mutableStateOf(uiState.pregnancyLmpDate.orEmpty()) }
    var dueDateInput by remember(uiState.pregnancyDueDate) { mutableStateOf(uiState.pregnancyDueDate.orEmpty()) }

    var checkInDate by remember { mutableStateOf(CycleCalculator.todayIsoLocal()) }
    var kickCountInput by remember { mutableStateOf("") }
    var bpInput by remember { mutableStateOf("") }
    var checkInNotes by remember { mutableStateOf("") }
    var warningFlagged by remember { mutableStateOf(false) }

    var periDate by remember { mutableStateOf(CycleCalculator.todayIsoLocal()) }
    var hotFlashCount by remember { mutableIntStateOf(0) }
    var nightSweats by remember { mutableIntStateOf(0) }
    var sleepDisruption by remember { mutableIntStateOf(0) }
    var cycleShiftNote by remember { mutableStateOf("") }
    var periNotes by remember { mutableStateOf("") }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.life_stage_screen_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    CalmSectionCard {
                        Text(
                            text = stringResource(R.string.life_stage_mode_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = uiState.trackingMode.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CycleTrackingMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiState.trackingMode == mode,
                                    onClick = { onSelectTrackingMode(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("tracking_mode_${mode.name.lowercase()}"),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = uiState.trackingMode.safetyNote,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    uiState.lifeStageError?.let { err ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    uiState.lifeStageStatus?.let { msg ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(shape = MaterialTheme.shapes.medium, color = extended.wellnessContainer) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.onWellnessContainer,
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                            )
                        }
                    }

                    if (uiState.trackingMode == CycleTrackingMode.TRYING_TO_CONCEIVE) {
                        Spacer(modifier = Modifier.height(14.dp))
                        CalmSectionCard {
                            Text(
                                text = stringResource(R.string.life_stage_ttc_card_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.life_stage_ttc_card_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FilledTonalButton(
                                onClick = onOpenFertilityLogs,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("life_stage_open_fertility"),
                            ) {
                                Text(stringResource(R.string.fertility_screen_title))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeader(title = stringResource(R.string.pregnancy_section_title))
                    Spacer(modifier = Modifier.height(10.dp))

                    SafetyEscalationBanner(
                        title = stringResource(R.string.pregnancy_warning_banner_title),
                        body = stringResource(R.string.pregnancy_warning_banner_body),
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    CalmSectionCard {
                        val milestone = uiState.pregnancyMilestone
                        if (milestone != null) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth().testTag("pregnancy_milestone_summary"),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "Week ${milestone.gestationalWeeks} + ${milestone.gestationalRemainderDays}d · Trimester ${milestone.trimester}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Estimated Due Date: ${milestone.estimatedDueDateIso} (${milestone.daysRemaining} days remaining)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = milestone.milestoneNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        OutlinedTextField(
                            value = lmpInput,
                            onValueChange = { lmpInput = it },
                            label = { Text(stringResource(R.string.pregnancy_lmp_label)) },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("pregnancy_lmp_input"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = dueDateInput,
                            onValueChange = { dueDateInput = it },
                            label = { Text(stringResource(R.string.pregnancy_edd_label)) },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("pregnancy_edd_input"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { onUpdatePregnancyDates(lmpInput, dueDateInput) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pregnancy_save_dates_button"),
                        ) {
                            Text(stringResource(R.string.pregnancy_save_dates_cta))
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.pregnancy_checkin_form_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = checkInDate,
                            onValueChange = { checkInDate = it },
                            label = { Text(stringResource(R.string.fertility_date_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = kickCountInput,
                                onValueChange = { kickCountInput = it.filter { ch -> ch in '0'..'9' } },
                                label = { Text(stringResource(R.string.pregnancy_kicks_label)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("pregnancy_kicks_input"),
                            )
                            OutlinedTextField(
                                value = bpInput,
                                onValueChange = { bpInput = it },
                                label = { Text(stringResource(R.string.pregnancy_bp_label)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("pregnancy_bp_input"),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = checkInNotes,
                            onValueChange = { checkInNotes = it },
                            label = { Text(stringResource(R.string.pregnancy_notes_label)) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("pregnancy_notes_input"),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Checkbox(
                                checked = warningFlagged,
                                onCheckedChange = { warningFlagged = it },
                                modifier = Modifier.testTag("pregnancy_warning_checkbox"),
                            )
                            Text(
                                text = stringResource(R.string.pregnancy_flag_warning_label),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onSavePregnancyCheckIn(
                                    checkInDate,
                                    uiState.pregnancyMilestone?.gestationalWeeks,
                                    kickCountInput.toIntOrNull(),
                                    bpInput,
                                    checkInNotes,
                                    warningFlagged,
                                )
                                checkInNotes = ""
                                kickCountInput = ""
                                bpInput = ""
                                warningFlagged = false
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pregnancy_save_checkin_button"),
                        ) {
                            Text(stringResource(R.string.pregnancy_save_checkin_cta))
                        }

                        if (uiState.pregnancyCheckIns.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            uiState.pregnancyCheckIns.take(5).forEach { chk ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val weekStr = chk.gestationalWeek?.let { "Wk $it · " }.orEmpty()
                                        Text(
                                            text = "$weekStr${chk.date}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(text = chk.notes, style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(
                                        onClick = { onDeletePregnancyCheckIn(chk.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_entry))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeader(title = stringResource(R.string.perimenopause_section_title))
                    Spacer(modifier = Modifier.height(10.dp))

                    CalmSectionCard {
                        OutlinedTextField(
                            value = periDate,
                            onValueChange = { periDate = it },
                            label = { Text(stringResource(R.string.fertility_date_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.perimenopause_hot_flashes, hotFlashCount),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Row {
                                IconButton(
                                    onClick = { hotFlashCount = (hotFlashCount - 1).coerceAtLeast(0) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("peri_hotflash_minus"),
                                ) {
                                    Icon(Icons.Outlined.Remove, contentDescription = stringResource(R.string.cd_decrease_hot_flashes))
                                }
                                IconButton(
                                    onClick = { hotFlashCount = (hotFlashCount + 1).coerceAtMost(50) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("peri_hotflash_plus"),
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.cd_increase_hot_flashes))
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.perimenopause_night_sweats, nightSweats),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Slider(
                            value = nightSweats.toFloat(),
                            onValueChange = { nightSweats = it.roundToInt() },
                            valueRange = 0f..10f,
                            steps = 9,
                            modifier = Modifier.testTag("peri_night_sweats_slider"),
                        )
                        Text(
                            text = stringResource(R.string.perimenopause_sleep_disruption, sleepDisruption),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Slider(
                            value = sleepDisruption.toFloat(),
                            onValueChange = { sleepDisruption = it.roundToInt() },
                            valueRange = 0f..10f,
                            steps = 9,
                            modifier = Modifier.testTag("peri_sleep_slider"),
                        )
                        OutlinedTextField(
                            value = cycleShiftNote,
                            onValueChange = { cycleShiftNote = it },
                            label = { Text(stringResource(R.string.perimenopause_shift_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("peri_shift_input"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = periNotes,
                            onValueChange = { periNotes = it },
                            label = { Text(stringResource(R.string.fertility_notes_label)) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("peri_notes_input"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                onSavePerimenopauseLog(
                                    periDate,
                                    hotFlashCount,
                                    nightSweats,
                                    sleepDisruption,
                                    cycleShiftNote,
                                    periNotes,
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("peri_save_button"),
                        ) {
                            Text(stringResource(R.string.perimenopause_save_cta))
                        }

                        if (uiState.perimenopauseLogs.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            uiState.perimenopauseLogs.take(5).forEach { log ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${log.date} · Flashes: ${log.hotFlashCount}, Sweats: ${log.nightSweatsSeverity}/10, Sleep: ${log.sleepDisruptionSeverity}/10",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        log.cycleShiftNote?.let { shift ->
                                            Text(text = shift, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeletePerimenopauseLog(log.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_entry))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
