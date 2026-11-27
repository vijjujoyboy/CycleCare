package com.example.features.calendar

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.application.CycleCareUiState
import com.example.application.PeriodDraft
import com.example.domain.CycleCalculator
import com.example.domain.CycleDurationTrendCalculator
import com.example.domain.FertileWindowAlertStatus
import com.example.domain.PredictionConfidence
import com.example.domain.model.CyclePhase
import com.example.domain.model.FlowIntensity
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.PeriodEntryEntity
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleCareSubScreenTopBar
import com.example.ui.components.LocalStorageBanner
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras
import java.util.Locale

private fun monthName(month: Int): String = CycleCalculator.monthDisplayName(month)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    uiState: CycleCareUiState,
    onSelectDay: (Int) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onJumpToToday: () -> Unit,
    onLogDayFlow: (periodEntryId: String, date: String, flow: FlowIntensity) -> Unit,
    onAddPeriodForSelectedDate: (String) -> Unit,
    onEditPeriod: (PeriodEntryEntity) -> Unit,
    onOpenSymptomSheet: (String) -> Unit,
    onOpenDateDetails: () -> Unit,
    onMarkCycleStart: (String) -> Unit = onAddPeriodForSelectedDate,
    onQuickSetFlow: (date: String, flow: FlowIntensity) -> Unit = { _, _ -> },
    onQuickToggleSymptom: (date: String, category: SymptomCategory) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val monthModel = uiState.calendarMonthModel
    val selectedDayModel = monthModel.days.firstOrNull { it.dayOfMonth == uiState.selectedCalendarDay }
    val selectedIso = selectedDayModel?.isoDate ?: String.format(
        Locale.US,
        "%04d-%02d-%02d",
        uiState.calendarYear,
        uiState.calendarMonth,
        uiState.selectedCalendarDay,
    )

    val selectedPeriods = uiState.periods.filter { p ->
        val selEpoch = CycleCalculator.toEpochDay(selectedIso)
        val s = CycleCalculator.toEpochDay(p.startDate)
        val e = p.endDate?.let { CycleCalculator.toEpochDay(it) } ?: s
        selEpoch != null && s != null && e != null && selEpoch in s..e
    }
    val selectedSymptoms = uiState.symptoms.filter { it.date == selectedIso }
    val selectedCheckIn = uiState.dailyCheckIns.firstOrNull { it.date == selectedIso }

    val activeSymptomCategories = buildSet {
        selectedSymptoms.forEach { sym ->
            runCatching { SymptomCategory.valueOf(sym.symptomCode) }.getOrNull()?.let { add(it) }
        }
        selectedCheckIn?.discomfortTagsCsv
            ?.split(",")
            ?.mapNotNull { token ->
                val clean = token.trim()
                if (clean.isEmpty()) null else runCatching { SymptomCategory.valueOf(clean) }.getOrNull()
            }
            ?.forEach { add(it) }
    }

    val selectedFlowIntensity = selectedDayModel?.flowIntensity
        ?: selectedCheckIn?.flowIntensity
            ?.let { raw -> runCatching { com.example.domain.model.DailyFlowLevel.valueOf(raw).flowIntensity }.getOrNull() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 20.dp),
    ) {
        ResponsiveScreenContainer {
            Text(
                text = stringResource(R.string.calendar_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(modifier = Modifier.height(10.dp))
            LocalStorageBanner()
            Spacer(modifier = Modifier.height(16.dp))

            CycleTrackingCalendarComponent(
                monthModel = monthModel,
                selectedDay = uiState.selectedCalendarDay,
                selectedIsoDate = selectedIso,
                selectedDayModel = selectedDayModel,
                selectedFlowIntensity = selectedFlowIntensity,
                activeSymptomCategories = activeSymptomCategories,
                onSelectDay = onSelectDay,
                onPreviousMonth = { onShiftMonth(-1) },
                onNextMonth = { onShiftMonth(1) },
                onJumpToToday = onJumpToToday,
                onMarkCycleStart = { iso -> onMarkCycleStart(iso) },
                onEditCycleDates = { iso ->
                    val existing = selectedPeriods.firstOrNull()
                    if (existing != null) onEditPeriod(existing) else onAddPeriodForSelectedDate(iso)
                },
                onSelectFlowIntensity = { flow ->
                    val matchingPeriod = selectedPeriods.firstOrNull()
                    if (matchingPeriod != null) {
                        onLogDayFlow(matchingPeriod.id, selectedIso, flow)
                    } else {
                        onQuickSetFlow(selectedIso, flow)
                    }
                },
                onToggleSymptomCategory = { category ->
                    onQuickToggleSymptom(selectedIso, category)
                },
                onOpenFullSymptomSheet = onOpenSymptomSheet,
                errorMessage = uiState.globalError,
            )

            Spacer(modifier = Modifier.height(16.dp))

            val durationTrends = remember(uiState.periods, uiState.cycleRegularity) {
                CycleDurationTrendCalculator.buildMonthlyTrends(
                    periods = uiState.periods,
                    regularity = uiState.cycleRegularity,
                )
            }
            CycleDurationTrendChartCard(trends = durationTrends)

            Spacer(modifier = Modifier.height(16.dp))

            val prediction = uiState.cycleSummary.prediction
            val extended = CycleCareThemeExtras.colors
            CalmSectionCard(modifier = Modifier.testTag("calendar_prediction_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.calendar_prediction_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    val (badgeBg, badgeFg) = when (prediction.confidence) {
                        PredictionConfidence.HIGHER -> extended.wellnessContainer to extended.onWellnessContainer
                        PredictionConfidence.MODERATE -> extended.lavenderCard to extended.onLavenderCard
                        PredictionConfidence.LOW -> extended.safetyContainer to extended.onSafetyContainer
                    }
                    StatusPillBadge(
                        text = "${prediction.confidence.label} · ${prediction.regularityProfile.label}",
                        containerColor = badgeBg,
                        contentColor = badgeFg,
                        icon = null,
                        modifier = Modifier.testTag("calendar_prediction_confidence_badge"),
                    )
                }
                if (prediction.mlBacked) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusPillBadge(
                            text = stringResource(R.string.calendar_tflite_badge),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            icon = null,
                            modifier = Modifier.testTag("calendar_tflite_badge"),
                        )
                        if (prediction.fertileWindowAlert.status != FertileWindowAlertStatus.NONE) {
                            StatusPillBadge(
                                text = prediction.fertileWindowAlert.status.badgeLabel,
                                containerColor = extended.wellnessContainer,
                                contentColor = extended.onWellnessContainer,
                                icon = null,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (prediction.predictedPeriodStart != null &&
                    prediction.predictedPeriodEarliest != null &&
                    prediction.predictedPeriodLatest != null
                ) {
                    Text(
                        text = stringResource(
                            R.string.calendar_prediction_period_range,
                            prediction.predictedPeriodStart,
                            prediction.predictedPeriodEarliest,
                            prediction.predictedPeriodLatest,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("calendar_prediction_period_text"),
                    )
                    if (prediction.fertileWindowStart != null && prediction.fertileWindowEnd != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.calendar_prediction_fertile_range,
                                prediction.fertileWindowStart,
                                prediction.fertileWindowEnd,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.wellnessTeal,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("calendar_prediction_fertile_text"),
                        )
                    }
                    prediction.estimatedOvulationDate?.let { ovDate ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.calendar_prediction_ovulation_text, ovDate),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("calendar_prediction_ovulation_text"),
                        )
                    }
                    if (prediction.fertileWindowAlert.status != FertileWindowAlertStatus.NONE) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = extended.wellnessContainer.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calendar_fertile_alert_banner"),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = prediction.fertileWindowAlert.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = extended.onWellnessContainer,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = prediction.fertileWindowAlert.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.onWellnessContainer,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = prediction.explanationSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("calendar_prediction_explanation"),
                    )
                    if (prediction.mlBacked && prediction.mlValidationMaeDays != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.calendar_tflite_dataset_note,
                                1665,
                                prediction.mlValidationMaeDays,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.testTag("calendar_tflite_dataset_note"),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_fertility_caution),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.calendar_prediction_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            CalmSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.calendar_selected_date, selectedIso),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    selectedDayModel?.cycleDayNumber?.let { cycleDay ->
                        Text(
                            text = stringResource(R.string.calendar_cycle_day_chip, cycleDay),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (selectedPeriods.isEmpty() &&
                    selectedSymptoms.isEmpty() &&
                    selectedCheckIn == null &&
                    selectedDayModel?.isPredictedPeriod != true &&
                    selectedDayModel?.isEstimatedFertile != true &&
                    selectedDayModel?.predictedPhase == null &&
                    selectedDayModel?.isPastCycleDay != true
                ) {
                    Text(
                        text = stringResource(R.string.calendar_no_entries),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    if (selectedCheckIn != null) {
                        val moodText = selectedCheckIn.mood?.let { m ->
                            runCatching { com.example.domain.model.DailyMoodOption.valueOf(m).label }.getOrDefault(m)
                        }
                        val flowText = runCatching {
                            com.example.domain.model.DailyFlowLevel.valueOf(selectedCheckIn.flowIntensity)
                        }.getOrDefault(com.example.domain.model.DailyFlowLevel.NONE)
                            .takeIf { it != com.example.domain.model.DailyFlowLevel.NONE }
                            ?.label
                        val parts = buildList {
                            moodText?.let { add("Mood: $it") }
                            flowText?.let { add("Flow: $it") }
                            if (selectedCheckIn.discomfortLevel > 0) {
                                add("Discomfort: ${selectedCheckIn.discomfortLevel}/10")
                            }
                        }
                        if (parts.isNotEmpty()) {
                            Text(
                                text = parts.joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("calendar_selected_checkin_summary"),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    if (selectedDayModel?.isPredictedPeriod == true && selectedPeriods.isEmpty()) {
                        Text(
                            text = "${stringResource(R.string.calendar_legend_predicted)} (${stringResource(R.string.home_prediction_disclaimer)})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    if (selectedDayModel?.isEstimatedFertile == true && selectedPeriods.isEmpty()) {
                        Text(
                            text = stringResource(R.string.calendar_fertile_day_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.wellnessTeal,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    if (selectedDayModel?.predictedPhase != null && selectedPeriods.isEmpty()) {
                        val phase = selectedDayModel.predictedPhase
                        val (phaseBg, phaseFg) = when (phase) {
                            CyclePhase.MENSTRUAL -> extended.periodContainer to extended.onPeriodContainer
                            CyclePhase.FOLLICULAR -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            CyclePhase.OVULATORY -> extended.wellnessContainer to extended.onWellnessContainer
                            CyclePhase.LUTEAL -> extended.lavenderCard to extended.onLavenderCard
                            CyclePhase.GENERAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        StatusPillBadge(
                            text = stringResource(R.string.calendar_predicted_phase_label, phase.label),
                            containerColor = phaseBg,
                            contentColor = phaseFg,
                            icon = null,
                            modifier = Modifier.testTag("calendar_selected_phase_detail"),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    if (selectedDayModel?.isPastCycleDay == true &&
                        selectedDayModel.cycleDayNumber != null &&
                        selectedPeriods.isEmpty() &&
                        selectedSymptoms.isEmpty() &&
                        selectedCheckIn == null
                    ) {
                        Text(
                            text = stringResource(R.string.calendar_past_cycle_badge, selectedDayModel.cycleDayNumber),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("calendar_selected_past_cycle_detail"),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    selectedPeriods.forEach { period ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Period: ${period.startDate} → ${period.endDate ?: "Ongoing"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            IconButton(
                                onClick = { onEditPeriod(period) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit period")
                            }
                        }
                    }
                    selectedSymptoms.forEach { sym ->
                        val label = runCatching { SymptomCategory.valueOf(sym.symptomCode).label }
                            .getOrDefault(sym.symptomCode)
                        Text(
                            text = "Symptom: $label${sym.severity?.let { " ($it/10)" } ?: ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { onAddPeriodForSelectedDate(selectedIso) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("calendar_add_period_button"),
                    ) {
                        Text(stringResource(R.string.calendar_add_entry))
                    }
                    FilledTonalButton(
                        onClick = { onOpenSymptomSheet(selectedIso) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("calendar_log_symptoms_button"),
                    ) {
                        Text(stringResource(R.string.home_action_log_symptoms))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenDateDetails,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("calendar_date_details_button"),
                ) {
                    Text(stringResource(R.string.calendar_view_details))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodEntryScreen(
    draft: PeriodDraft,
    periods: List<PeriodEntryEntity>,
    onUpdateDraft: ((PeriodDraft) -> PeriodDraft) -> Unit,
    onSavePeriod: () -> Unit,
    onEditExisting: (PeriodEntryEntity) -> Unit,
    onDeletePeriod: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.period_entry_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    LocalStorageBanner()
                    Spacer(modifier = Modifier.height(16.dp))

                    CalmSectionCard {
                        OutlinedTextField(
                            value = draft.startDate,
                            onValueChange = { valStr -> onUpdateDraft { it.copy(startDate = valStr) } },
                            label = { Text(stringResource(R.string.period_start_date)) },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("period_start_date_input"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.period_ongoing),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Switch(
                                checked = draft.isOngoing,
                                onCheckedChange = { ongoing -> onUpdateDraft { it.copy(isOngoing = ongoing) } },
                                modifier = Modifier.testTag("period_ongoing_switch"),
                            )
                        }
                        if (!draft.isOngoing) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = draft.endDate,
                                onValueChange = { valStr -> onUpdateDraft { it.copy(endDate = valStr) } },
                                label = { Text(stringResource(R.string.period_end_date)) },
                                placeholder = { Text("YYYY-MM-DD") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("period_end_date_input"),
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.period_flow_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FlowIntensity.entries.forEach { flow ->
                                FilterChip(
                                    selected = draft.flow == flow,
                                    onClick = { onUpdateDraft { it.copy(flow = flow) } },
                                    label = { Text(flow.label) },
                                    modifier = Modifier.testTag("flow_chip_${flow.name.lowercase()}"),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.period_spotting_rule),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = draft.notes,
                            onValueChange = { notes -> onUpdateDraft { it.copy(notes = notes) } },
                            label = { Text(stringResource(R.string.period_notes_label)) },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("period_notes_input"),
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    draft.errorMessage?.let { errorMsg ->
                        CalmSectionCard(containerColor = CycleCareThemeExtras.colors.periodContainer) {
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CycleCareThemeExtras.colors.onPeriodContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    if (draft.savedBannerVisible) {
                        CalmSectionCard(containerColor = CycleCareThemeExtras.colors.wellnessContainer) {
                            Text(
                                text = stringResource(R.string.period_saved_feedback),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CycleCareThemeExtras.colors.onWellnessContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Button(
                        onClick = onSavePeriod,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("period_save_button"),
                    ) {
                        Text(stringResource(R.string.period_save_local))
                    }

                    if (periods.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(22.dp))
                        Text(
                            text = stringResource(R.string.period_history_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CalmSectionCard {
                            periods.forEachIndexed { idx, entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${entry.startDate} → ${entry.endDate ?: "Ongoing"}",
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = entry.status.replaceFirstChar { it.uppercase() },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = { onEditExisting(entry) },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit period")
                                    }
                                    IconButton(
                                        onClick = { onDeletePeriod(entry.id) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("delete_period_${entry.id}"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.period_delete),
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                if (idx < periods.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DateDetailsScreen(
    uiState: CycleCareUiState,
    onEditPeriod: (String) -> Unit,
    onLogSymptoms: (String) -> Unit,
    onOpenPainRelief: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iso = String.format(
        Locale.US,
        "%04d-%02d-%02d",
        uiState.calendarYear,
        uiState.calendarMonth,
        uiState.selectedCalendarDay,
    )
    val dayPeriods = uiState.periods.filter { p ->
        val sel = CycleCalculator.toEpochDay(iso)
        val s = CycleCalculator.toEpochDay(p.startDate)
        val e = p.endDate?.let { CycleCalculator.toEpochDay(it) } ?: s
        sel != null && s != null && e != null && sel in s..e
    }
    val daySymptoms = uiState.symptoms.filter { it.date == iso }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.date_details_title),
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
                            text = "${monthName(uiState.calendarMonth)} ${uiState.selectedCalendarDay}, ${uiState.calendarYear}",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (dayPeriods.isEmpty() && daySymptoms.isEmpty()) {
                            Text(
                                text = stringResource(R.string.calendar_no_entries),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            dayPeriods.forEach { period ->
                                Text(
                                    text = "Recorded period: ${period.startDate} to ${period.endDate ?: "Ongoing"}",
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            daySymptoms.forEach { sym ->
                                val label = runCatching { SymptomCategory.valueOf(sym.symptomCode).label }
                                    .getOrDefault(sym.symptomCode)
                                Text(
                                    text = "Symptom: $label${sym.severity?.let { " ($it/10)" } ?: ""}",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { onEditPeriod(iso) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("date_details_edit_period_button"),
                    ) {
                        Icon(Icons.Outlined.EditCalendar, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(stringResource(R.string.calendar_add_entry))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onLogSymptoms(iso) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("date_details_symptoms_button"),
                    ) {
                        Text(stringResource(R.string.date_details_open_symptoms))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenPainRelief,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("date_details_pain_button"),
                    ) {
                        Icon(Icons.Outlined.Healing, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(stringResource(R.string.date_details_open_pain))
                    }
                }
            }
        }
    }
}
