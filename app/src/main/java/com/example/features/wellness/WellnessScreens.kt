package com.example.features.wellness

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.PregnantWoman
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.application.PainSessionDraft
import com.example.application.SymptomDraft
import com.example.domain.CycleCalculator
import com.example.domain.model.DailyEnergyLevel
import com.example.domain.model.DailyFlowLevel
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.PainLocation
import com.example.domain.model.PainType
import com.example.domain.model.RemedyFeedbackOption
import com.example.domain.model.SamplePreviewData
import com.example.domain.model.SymptomCategory
import com.example.infrastructure.database.DailySymptomCheckInEntity
import com.example.infrastructure.database.SymptomLogEntity
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleCareSubScreenTopBar
import com.example.ui.components.LocalStorageBanner
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.SafetyEscalationBanner
import com.example.ui.theme.CycleCareThemeExtras
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun WellnessHubScreen(
    onOpenSymptomLog: () -> Unit,
    onOpenPainAssessment: () -> Unit,
    onOpenComfortMeasures: () -> Unit,
    onOpenPhaseJournal: () -> Unit = {},
    onOpenFertilityLogs: () -> Unit = {},
    onOpenHealthRecords: () -> Unit = {},
    onOpenLifeStageCare: () -> Unit = {},
    onOpenEducationLibrary: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 20.dp),
    ) {
        ResponsiveScreenContainer {
            Text(
                text = stringResource(R.string.wellness_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.wellness_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(16.dp))

            WellnessDestinationCard(
                title = stringResource(R.string.wellness_card_symptoms_title),
                description = stringResource(R.string.wellness_card_symptoms_desc),
                icon = Icons.Outlined.EditNote,
                onClick = onOpenSymptomLog,
                modifier = Modifier.testTag("wellness_symptoms_card"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            WellnessDestinationCard(
                title = stringResource(R.string.wellness_card_phase_journal_title),
                description = stringResource(R.string.wellness_card_phase_journal_desc),
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                onClick = onOpenPhaseJournal,
                modifier = Modifier.testTag("wellness_phase_journal_card"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            WellnessDestinationCard(
                title = stringResource(R.string.wellness_card_pain_title),
                description = stringResource(R.string.wellness_card_pain_desc),
                icon = Icons.Outlined.Healing,
                onClick = onOpenPainAssessment,
                modifier = Modifier.testTag("wellness_pain_card"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            WellnessDestinationCard(
                title = stringResource(R.string.wellness_card_comfort_title),
                description = stringResource(R.string.wellness_card_comfort_desc),
                icon = Icons.Outlined.SelfImprovement,
                onClick = onOpenComfortMeasures,
                modifier = Modifier.testTag("wellness_comfort_card"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            WellnessDestinationCard(
                title = stringResource(R.string.wellness_card_fertility_title),
                description = stringResource(R.string.wellness_card_fertility_desc),
                icon = Icons.Outlined.Science,
                onClick = onOpenFertilityLogs,
                modifier = Modifier.testTag("wellness_fertility_card"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            WellnessDestinationCard(
                title = stringResource(R.string.wellness_card_records_title),
                description = stringResource(R.string.wellness_card_records_desc),
                icon = Icons.Outlined.FolderShared,
                onClick = onOpenHealthRecords,
                modifier = Modifier.testTag("wellness_records_card"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            WellnessDestinationCard(
                title = stringResource(R.string.wellness_card_life_stage_title),
                description = stringResource(R.string.wellness_card_life_stage_desc),
                icon = Icons.Outlined.PregnantWoman,
                onClick = onOpenLifeStageCare,
                modifier = Modifier.testTag("wellness_life_stage_card"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            WellnessDestinationCard(
                title = stringResource(R.string.wellness_card_education_title),
                description = stringResource(R.string.wellness_card_education_desc),
                icon = Icons.AutoMirrored.Outlined.LibraryBooks,
                onClick = onOpenEducationLibrary,
                modifier = Modifier.testTag("wellness_education_card"),
            )
            Spacer(modifier = Modifier.height(16.dp))

            SafetyEscalationBanner(
                title = stringResource(R.string.pain_safety_title),
                body = stringResource(R.string.pain_safety_body),
            )
        }
    }
}

@Composable
private fun WellnessDestinationCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(12.dp).size(24.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SymptomLogScreen(
    draft: SymptomDraft,
    savedSymptoms: List<SymptomLogEntity>,
    onUpdateDate: (String) -> Unit,
    onToggleCategory: (SymptomCategory) -> Unit,
    onUpdateSeverity: (Int) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onSave: () -> Unit,
    onDeleteSymptom: (String) -> Unit,
    onBack: () -> Unit,
    savedCheckIns: List<DailySymptomCheckInEntity> = emptyList(),
    onSelectMood: (DailyMoodOption?) -> Unit = {},
    onSelectEnergy: (DailyEnergyLevel?) -> Unit = {},
    onSelectFlow: (DailyFlowLevel) -> Unit = {},
    onEditCheckIn: (DailySymptomCheckInEntity) -> Unit = {},
    onDeleteCheckIn: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val todayIso = remember { CycleCalculator.todayIsoLocal() }
    val yesterdayIso = remember(todayIso) { CycleCalculator.addDays(todayIso, -1) ?: todayIso }
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.symptom_log_title),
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
                            value = draft.date,
                            onValueChange = onUpdateDate,
                            label = { Text(stringResource(R.string.symptom_date_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("symptom_date_input"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = draft.date.trim() == todayIso,
                                onClick = { onUpdateDate(todayIso) },
                                label = { Text(stringResource(R.string.symptom_date_today_chip)) },
                                modifier = Modifier.testTag("symptom_date_today_chip"),
                            )
                            FilterChip(
                                selected = draft.date.trim() == yesterdayIso,
                                onClick = { onUpdateDate(yesterdayIso) },
                                label = { Text(stringResource(R.string.symptom_date_yesterday_chip)) },
                                modifier = Modifier.testTag("symptom_date_yesterday_chip"),
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        DailySymptomCheckInForm(
                            draft = draft,
                            tagPrefix = "symptom_",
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
                                modifier = Modifier.testTag("symptom_form_error"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (draft.savedBannerVisible) {
                        CalmSectionCard(
                            containerColor = extended.wellnessContainer,
                            modifier = Modifier.testTag("symptom_saved_banner"),
                        ) {
                            Text(
                                text = stringResource(R.string.symptom_saved_feedback),
                                style = MaterialTheme.typography.bodyMedium,
                                color = extended.onWellnessContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Button(
                        onClick = onSave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("symptom_save_button"),
                    ) {
                        Text(stringResource(R.string.symptom_save))
                    }

                    if (savedCheckIns.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(22.dp))
                        Text(
                            text = stringResource(R.string.symptom_checkin_history_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        savedCheckIns.take(7).forEachIndexed { idx, checkIn ->
                            DailyCheckInSummaryCard(
                                checkIn = checkIn,
                                tagPrefix = "symptom_history_${checkIn.date}_",
                                onEdit = onEditCheckIn,
                                onDelete = onDeleteCheckIn,
                            )
                            if (idx < savedCheckIns.take(7).lastIndex) {
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }

                    if (savedSymptoms.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(22.dp))
                        Text(
                            text = stringResource(R.string.symptom_history_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CalmSectionCard {
                            val list = savedSymptoms.take(10)
                            list.forEachIndexed { index, item ->
                                val catLabel = runCatching {
                                    SymptomCategory.valueOf(item.symptomCode).label
                                }.getOrDefault(item.symptomCode)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.date} · $catLabel${item.severity?.let { " ($it/10)" } ?: ""}",
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        item.notes?.let { note ->
                                            Text(
                                                text = note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteSymptom(item.id) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("delete_symptom_${item.id}"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete symptom",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                if (index < list.lastIndex) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PainAssessmentScreen(
    session: PainSessionDraft,
    onUpdatePain: (Int?, PainLocation?, PainType?) -> Unit,
    onContinueToComfort: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.pain_title),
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
                        title = stringResource(R.string.pain_safety_title),
                        body = stringResource(R.string.pain_safety_body),
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    CalmSectionCard {
                        Text(
                            text = stringResource(R.string.pain_intensity_question),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.pain_intensity_value, session.intensity),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Slider(
                            value = session.intensity.toFloat(),
                            onValueChange = { onUpdatePain(it.roundToInt().coerceIn(1, 10), null, null) },
                            valueRange = 1f..10f,
                            steps = 8,
                            modifier = Modifier.testTag("pain_intensity_slider"),
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.pain_location_question),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PainLocation.entries.forEach { loc ->
                                FilterChip(
                                    selected = session.location == loc,
                                    onClick = { onUpdatePain(null, loc, null) },
                                    label = { Text(loc.label) },
                                    modifier = Modifier.testTag("pain_location_${loc.name.lowercase()}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.pain_type_question),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PainType.entries.forEach { type ->
                                FilterChip(
                                    selected = session.painType == type,
                                    onClick = { onUpdatePain(null, null, type) },
                                    label = { Text(type.label) },
                                    modifier = Modifier.testTag("pain_type_${type.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = onContinueToComfort,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("pain_continue_button"),
                    ) {
                        Text(stringResource(R.string.pain_continue))
                    }
                }
            }
        }
    }
}

@Composable
fun ComfortMeasuresScreen(
    onStartTimer: (remedyId: String, title: String, minutes: Int) -> Unit,
    onOpenFeedback: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.comfort_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    Text(
                        text = stringResource(R.string.comfort_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    SamplePreviewData.comfortMeasures.forEach { measure ->
                        CalmSectionCard {
                            Text(
                                text = measure.title,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = measure.summary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = measure.guidance,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = measure.safetyNote,
                                style = MaterialTheme.typography.labelMedium,
                                color = CycleCareThemeExtras.colors.safetyAccent,
                            )
                            if (measure.defaultDurationMinutes != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        onStartTimer(measure.id, measure.title, measure.defaultDurationMinutes)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("comfort_timer_btn_${measure.id}"),
                                ) {
                                    Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("${stringResource(R.string.comfort_start_timer)} (${measure.defaultDurationMinutes} min)")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    OutlinedButton(
                        onClick = onOpenFeedback,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("comfort_open_feedback_button"),
                    ) {
                        Text(stringResource(R.string.comfort_record_feedback))
                    }
                }
            }
        }
    }
}

@Composable
fun RemedyTimerScreen(
    remedyTitle: String,
    totalSeconds: Int,
    onFinishToFeedback: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var remainingSeconds by remember(totalSeconds) { mutableIntStateOf(totalSeconds) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning, remainingSeconds) {
        if (isRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
        } else if (remainingSeconds == 0) {
            isRunning = false
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val formatted = "%02d:%02d".format(mins, secs)

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.timer_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    CalmSectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            text = remedyTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { isRunning = !isRunning },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("timer_toggle_button"),
                            ) {
                                Text(
                                    if (isRunning) stringResource(R.string.timer_pause)
                                    else stringResource(R.string.timer_start),
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    isRunning = false
                                    remainingSeconds = totalSeconds
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("timer_reset_button"),
                            ) {
                                Text(stringResource(R.string.timer_reset))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    SafetyEscalationBanner(
                        title = stringResource(R.string.pain_safety_title),
                        body = stringResource(R.string.timer_safety_note),
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = onFinishToFeedback,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("timer_finish_button"),
                    ) {
                        Text(stringResource(R.string.timer_complete))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemedyFeedbackScreen(
    session: PainSessionDraft,
    onUpdateFeedback: (Int?, RemedyFeedbackOption?) -> Unit,
    onSaveFeedback: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.feedback_title),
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
                            text = session.selectedRemedyTitle,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.feedback_pain_before, session.intensity),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.feedback_pain_after, session.painAfter),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Slider(
                            value = session.painAfter.toFloat(),
                            onValueChange = { onUpdateFeedback(it.roundToInt().coerceIn(0, 10), null) },
                            valueRange = 0f..10f,
                            steps = 9,
                            modifier = Modifier.testTag("feedback_pain_after_slider"),
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.feedback_feeling_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RemedyFeedbackOption.entries.forEach { option ->
                                FilterChip(
                                    selected = session.feedback == option,
                                    onClick = { onUpdateFeedback(null, option) },
                                    label = { Text(option.label) },
                                    modifier = Modifier.testTag("feedback_chip_${option.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (session.feedbackSaved) {
                        CalmSectionCard(containerColor = extended.wellnessContainer) {
                            Text(
                                text = stringResource(R.string.feedback_saved),
                                style = MaterialTheme.typography.bodyMedium,
                                color = extended.onWellnessContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Button(
                        onClick = onSaveFeedback,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("feedback_save_button"),
                    ) {
                        Text(stringResource(R.string.feedback_save))
                    }
                }
            }
        }
    }
}
