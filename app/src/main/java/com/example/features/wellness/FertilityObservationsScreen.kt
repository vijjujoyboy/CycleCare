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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CycleCalculator
import com.example.domain.model.CervicalMucusType
import com.example.domain.model.LhTestResult
import com.example.infrastructure.database.FertilityObservationEntity
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleCareSubScreenTopBar
import com.example.ui.components.IsoDatePickerField
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.SafetyEscalationBanner
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CycleCareThemeExtras

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FertilityObservationsScreen(
    observations: List<FertilityObservationEntity>,
    statusMessage: String?,
    errorMessage: String?,
    onSaveObservation: (
        date: String,
        bbtCelsius: Double?,
        cervicalMucus: CervicalMucusType,
        lhTestResult: LhTestResult,
        notes: String?,
    ) -> Unit,
    onDeleteObservation: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dateInput by remember { mutableStateOf(CycleCalculator.todayIsoLocal()) }
    var bbtInput by remember { mutableStateOf("") }
    var selectedMucus by remember { mutableStateOf(CervicalMucusType.NONE) }
    var selectedLh by remember { mutableStateOf(LhTestResult.NOT_TESTED) }
    var notesInput by remember { mutableStateOf("") }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    val extended = CycleCareThemeExtras.colors

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.fertility_screen_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    SafetyEscalationBanner(
                        title = stringResource(R.string.fertility_non_contraception_title),
                        body = stringResource(R.string.fertility_non_contraception_body),
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    CalmSectionCard {
                        IsoDatePickerField(
                            value = dateInput,
                            onDateSelected = {
                                dateInput = it
                                localValidationError = null
                            },
                            label = stringResource(R.string.fertility_date_label),
                            maxDateIso = CycleCalculator.todayIsoLocal(),
                            fieldTestTag = "fertility_date_input",
                            pickerButtonTestTag = "fertility_date_picker_button",
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = bbtInput,
                            onValueChange = {
                                bbtInput = it
                                localValidationError = null
                            },
                            label = { Text(stringResource(R.string.fertility_bbt_label)) },
                            placeholder = { Text("36.55") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fertility_bbt_input"),
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.fertility_mucus_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CervicalMucusType.entries.forEach { mucus ->
                                FilterChip(
                                    selected = selectedMucus == mucus,
                                    onClick = { selectedMucus = mucus },
                                    label = { Text(mucus.label) },
                                    modifier = Modifier.testTag("fertility_mucus_${mucus.name.lowercase()}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.fertility_lh_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LhTestResult.entries.forEach { lh ->
                                FilterChip(
                                    selected = selectedLh == lh,
                                    onClick = { selectedLh = lh },
                                    label = { Text(lh.label) },
                                    modifier = Modifier.testTag("fertility_lh_${lh.name.lowercase()}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            label = { Text(stringResource(R.string.fertility_notes_label)) },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fertility_notes_input"),
                        )

                        val displayError = localValidationError ?: errorMessage
                        displayError?.let { err ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("fertility_error_text"),
                            )
                        }
                        statusMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = extended.wellnessContainer,
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.onWellnessContainer,
                                    modifier = Modifier.padding(10.dp).testTag("fertility_status_text"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                val trimmedBbt = bbtInput.trim()
                                val parsedBbt = if (trimmedBbt.isEmpty()) {
                                    null
                                } else {
                                    val valDouble = trimmedBbt.toDoubleOrNull()
                                    if (valDouble == null || valDouble !in 35.0..41.0) {
                                        localValidationError = "Enter a valid BBT in °C between 35.0 and 41.0."
                                        return@Button
                                    }
                                    valDouble
                                }
                                onSaveObservation(dateInput, parsedBbt, selectedMucus, selectedLh, notesInput)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("fertility_save_button"),
                        ) {
                            Text(stringResource(R.string.fertility_save_cta))
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeader(title = stringResource(R.string.fertility_history_title))
                    Spacer(modifier = Modifier.height(10.dp))

                    if (observations.isEmpty()) {
                        CalmSectionCard {
                            Text(
                                text = stringResource(R.string.fertility_history_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            observations.forEach { entry ->
                                val mucusLabel = runCatching { CervicalMucusType.valueOf(entry.cervicalMucus).label }
                                    .getOrDefault(entry.cervicalMucus)
                                val lhLabel = runCatching { LhTestResult.valueOf(entry.lhTestResult).label }
                                    .getOrDefault(entry.lhTestResult)
                                CalmSectionCard(modifier = Modifier.testTag("fertility_item_${entry.id}")) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.date,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            val parts = buildList {
                                                entry.bbtCelsius?.let { add("BBT: $it°C") }
                                                if (entry.cervicalMucus != CervicalMucusType.NONE.name) add("Mucus: $mucusLabel")
                                                if (entry.lhTestResult != LhTestResult.NOT_TESTED.name) add("LH: $lhLabel")
                                            }
                                            Text(
                                                text = parts.joinToString(" · ").ifEmpty { "Note logged" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            entry.notes?.let { note ->
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(text = note, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeleteObservation(entry.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("fertility_delete_${entry.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete_entry),
                                            )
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
}
