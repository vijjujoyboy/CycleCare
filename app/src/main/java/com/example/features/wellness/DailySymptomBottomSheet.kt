package com.example.features.wellness

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.application.SymptomDraft
import com.example.domain.model.DailyEnergyLevel
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras

/**
 * Modal bottom sheet for logging daily symptoms (mood, flow intensity, physical discomfort, notes)
 * linked directly to the currently selected date in the local Room database.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailySymptomBottomSheet(
    selectedDateIso: String,
    draft: SymptomDraft,
    existingSymptomsForDate: List<SymptomLogEntity>,
    onToggleCategory: (SymptomCategory) -> Unit,
    onUpdateSeverity: (Int) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onSave: () -> Unit,
    onDeleteSymptom: (String) -> Unit,
    onDismiss: () -> Unit,
    onSelectMood: (DailyMoodOption?) -> Unit = {},
    onSelectEnergy: (DailyEnergyLevel?) -> Unit = {},
    onSelectFlow: (DailyFlowLevel) -> Unit = {},
    existingCheckInForDate: DailySymptomCheckInEntity? = null,
    onEditCheckIn: (DailySymptomCheckInEntity) -> Unit = {},
    onDeleteCheckIn: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = CycleCareThemeExtras.colors
    val themeState = CycleCareThemeExtras.themeState

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier.testTag("daily_symptom_bottom_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.symptom_sheet_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusPillBadge(
                        text = stringResource(R.string.symptom_sheet_selected_date, selectedDateIso),
                        containerColor = extended.lavenderCard,
                        contentColor = extended.onLavenderCard,
                        icon = Icons.Outlined.CalendarToday,
                        modifier = Modifier.testTag("symptom_sheet_date_badge"),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = themeState.onToggleDarkMode,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("symptom_sheet_dark_mode_toggle"),
                    ) {
                        Icon(
                            imageVector = if (themeState.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.cd_toggle_dark_mode),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("symptom_sheet_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.symptom_sheet_close),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (existingCheckInForDate != null) {
                DailyCheckInSummaryCard(
                    checkIn = existingCheckInForDate,
                    tagPrefix = "symptom_sheet_",
                    onEdit = onEditCheckIn,
                    onDelete = onDeleteCheckIn,
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Individual symptom logs already saved in Room for this selected date
            if (existingSymptomsForDate.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.symptom_sheet_existing_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        existingSymptomsForDate.forEachIndexed { idx, entry ->
                            val label = runCatching { SymptomCategory.valueOf(entry.symptomCode).label }
                                .getOrDefault(entry.symptomCode)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$label${entry.severity?.let { " · $it/10" } ?: ""}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    entry.notes?.let { note ->
                                        Text(
                                            text = note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteSymptom(entry.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("symptom_sheet_delete_${entry.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.period_delete),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            if (idx < existingSymptomsForDate.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            DailySymptomCheckInForm(
                draft = draft,
                tagPrefix = "symptom_sheet_",
                onSelectMood = onSelectMood,
                onSelectEnergy = onSelectEnergy,
                onSelectFlow = onSelectFlow,
                onToggleCategory = onToggleCategory,
                onUpdateSeverity = onUpdateSeverity,
                onUpdateNotes = onUpdateNotes,
            )

            draft.errorMessage?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("symptom_sheet_error"),
                )
            }

            if (draft.savedBannerVisible) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = extended.wellnessContainer,
                ) {
                    Text(
                        text = stringResource(R.string.symptom_saved_feedback),
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.onWellnessContainer,
                        modifier = Modifier
                            .padding(12.dp)
                            .testTag("symptom_sheet_saved_banner"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("symptom_sheet_done_button"),
                ) {
                    Text(stringResource(R.string.symptom_sheet_close))
                }
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("symptom_sheet_save_button"),
                ) {
                    Text(stringResource(R.string.symptom_save))
                }
            }
        }
    }
}

