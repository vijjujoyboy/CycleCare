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
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.application.CycleCareUiState
import com.example.domain.EntrySentimentFlag
import com.example.domain.PhaseJournalSentimentUiState
import com.example.domain.model.CyclePhase
import com.example.domain.model.DailyMoodOption
import com.example.domain.model.PhaseJournalTag
import com.example.infrastructure.database.PhaseJournalEntryEntity
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleCareSubScreenTopBar
import com.example.ui.components.LocalStorageBanner
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhaseJournalScreen(
    uiState: CycleCareUiState,
    onUpdateDate: (String) -> Unit,
    onSelectPhase: (CyclePhase) -> Unit,
    onSelectTag: (PhaseJournalTag?) -> Unit,
    onSelectMood: (DailyMoodOption?) -> Unit,
    onUpdateTitle: (String) -> Unit,
    onUpdateReflectionText: (String) -> Unit,
    onApplyPrompt: (String) -> Unit,
    onSave: () -> Unit,
    onCancelEdit: () -> Unit,
    onEditEntry: (PhaseJournalEntryEntity) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onSelectFilter: (CyclePhase?) -> Unit,
    onBack: () -> Unit,
    onToggleAiInsights: (Boolean) -> Unit = {},
    onAnalyzeSentiment: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val draft = uiState.phaseJournalDraft
    val activePhase = uiState.cycleSummary.currentPhase
    val activeCycleDay = uiState.cycleSummary.currentCycleDay
    val filteredEntries = uiState.phaseJournalEntries.filter { entry ->
        val filter = uiState.selectedPhaseJournalFilter
        filter == null || entry.phase == filter.name
    }
    val entrySentimentById = (uiState.phaseJournalSentimentState as? PhaseJournalSentimentUiState.Success)
        ?.result
        ?.entryFlags
        ?.associateBy { it.entryId }
        .orEmpty()

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.phase_journal_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
            ) {
                ResponsiveScreenContainer {
                    Text(
                        text = stringResource(R.string.phase_journal_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LocalStorageBanner()
                    Spacer(modifier = Modifier.height(16.dp))

                    // Current Cycle Phase Hero Card
                    CalmSectionCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("phase_journal_current_phase_card"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPillBadge(
                                text = stringResource(R.string.phase_journal_current_phase_badge),
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                icon = Icons.AutoMirrored.Outlined.MenuBook,
                            )
                            activeCycleDay?.let { day ->
                                Text(
                                    text = stringResource(R.string.calendar_cycle_day_chip, day),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = activePhase.label,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = activePhase.shortDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp).padding(top = 2.dp),
                            )
                            Text(
                                text = stringResource(R.string.phase_journal_ai_context_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Guided prompts for selected phase
                    Text(
                        text = stringResource(R.string.phase_journal_prompts_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        draft.selectedPhase.reflectionPrompts.forEachIndexed { idx, prompt ->
                            AssistChip(
                                onClick = { onApplyPrompt(prompt) },
                                label = { Text(prompt) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("phase_journal_prompt_chip_$idx"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Composer Card
                    CalmSectionCard(
                        modifier = Modifier.testTag("phase_journal_composer_card"),
                    ) {
                        Text(
                            text = if (draft.editingId != null) {
                                stringResource(R.string.phase_journal_composer_edit_title)
                            } else {
                                stringResource(R.string.phase_journal_composer_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = stringResource(R.string.phase_journal_phase_label),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CyclePhase.entries.forEach { phase ->
                                FilterChip(
                                    selected = draft.selectedPhase == phase,
                                    onClick = { onSelectPhase(phase) },
                                    label = { Text(phase.label) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("phase_journal_phase_chip_${phase.name}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = draft.date,
                            onValueChange = onUpdateDate,
                            label = { Text(stringResource(R.string.phase_journal_date_label)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phase_journal_date_input"),
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.phase_journal_tag_label),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PhaseJournalTag.entries.forEach { tag ->
                                FilterChip(
                                    selected = draft.selectedTag == tag,
                                    onClick = { onSelectTag(tag) },
                                    label = { Text(tag.label) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("phase_journal_tag_chip_${tag.name}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.phase_journal_mood_label),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            DailyMoodOption.entries.forEach { mood ->
                                FilterChip(
                                    selected = draft.selectedMoodContext == mood,
                                    onClick = { onSelectMood(mood) },
                                    label = { Text(mood.label) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("phase_journal_mood_chip_${mood.name}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = draft.title,
                            onValueChange = onUpdateTitle,
                            label = { Text(stringResource(R.string.phase_journal_note_title_label)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phase_journal_title_input"),
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = draft.reflectionText,
                            onValueChange = onUpdateReflectionText,
                            label = { Text(stringResource(R.string.phase_journal_note_body_label)) },
                            placeholder = { Text(stringResource(R.string.phase_journal_note_body_placeholder)) },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phase_journal_notes_input"),
                        )

                        draft.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("phase_journal_error_text"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (draft.savedBannerVisible) {
                        CalmSectionCard(
                            containerColor = extended.wellnessContainer,
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {}
                                .testTag("phase_journal_saved_banner"),
                        ) {
                            Text(
                                text = stringResource(R.string.phase_journal_saved_feedback),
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
                            .testTag("phase_journal_save_button"),
                    ) {
                        Text(
                            if (draft.editingId != null) {
                                stringResource(R.string.phase_journal_update)
                            } else {
                                stringResource(R.string.phase_journal_save)
                            },
                        )
                    }

                    if (draft.editingId != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onCancelEdit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("phase_journal_cancel_edit_button"),
                        ) {
                            Text(stringResource(R.string.phase_journal_cancel_edit))
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    PhaseJournalSentimentCard(
                        sentimentState = uiState.phaseJournalSentimentState,
                        hasEntries = uiState.phaseJournalEntries.isNotEmpty(),
                        aiInsightsEnabled = uiState.aiInsightsEnabled,
                        onToggleAiInsights = onToggleAiInsights,
                        onAnalyzeSentiment = onAnalyzeSentiment,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    SectionHeader(title = stringResource(R.string.phase_journal_history_title))
                    Spacer(modifier = Modifier.height(10.dp))

                    // Filter chips by phase
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = uiState.selectedPhaseJournalFilter == null,
                            onClick = { onSelectFilter(null) },
                            label = { Text(stringResource(R.string.phase_journal_filter_all)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("phase_journal_filter_all"),
                        )
                        CyclePhase.entries.forEach { phase ->
                            FilterChip(
                                selected = uiState.selectedPhaseJournalFilter == phase,
                                onClick = { onSelectFilter(phase) },
                                label = { Text(phase.label) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("phase_journal_filter_${phase.name}"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (filteredEntries.isEmpty()) {
                        CalmSectionCard(
                            modifier = Modifier.testTag("phase_journal_empty_state"),
                        ) {
                            Text(
                                text = stringResource(R.string.phase_journal_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            filteredEntries.forEach { entry ->
                                PhaseJournalHistoryCard(
                                    entry = entry,
                                    sentimentFlag = entrySentimentById[entry.id],
                                    onEdit = { onEditEntry(entry) },
                                    onDelete = { onDeleteEntry(entry.id) },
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
private fun PhaseJournalHistoryCard(
    entry: PhaseJournalEntryEntity,
    sentimentFlag: EntrySentimentFlag?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = CycleCareThemeExtras.colors
    val phaseLabel = runCatching { CyclePhase.valueOf(entry.phase).label }.getOrDefault(entry.phase)
    val tagLabel = entry.contextTag?.let { code ->
        runCatching { PhaseJournalTag.valueOf(code).label }.getOrDefault(code)
    }
    val moodLabel = entry.moodContext?.let { code ->
        runCatching { DailyMoodOption.valueOf(code).label }.getOrDefault(code)
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("phase_journal_entry_${entry.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPillBadge(
                    text = if (entry.cycleDay != null) {
                        "$phaseLabel · Day ${entry.cycleDay}"
                    } else {
                        phaseLabel
                    },
                    containerColor = extended.lavenderCard,
                    contentColor = extended.onLavenderCard,
                    icon = null,
                )
                Text(
                    text = entry.date,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!tagLabel.isNullOrBlank() || !moodLabel.isNullOrBlank() || sentimentFlag != null) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tagLabel?.let {
                        StatusPillBadge(
                            text = it,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = null,
                        )
                    }
                    moodLabel?.let {
                        StatusPillBadge(
                            text = it,
                            containerColor = extended.wellnessContainer,
                            contentColor = extended.onWellnessContainer,
                            icon = null,
                        )
                    }
                    sentimentFlag?.let { flag ->
                        val (container, content, icon) = sentimentVisualTokens(flag.polarity)
                        val label = sentimentPolarityLabel(flag.polarity)
                        val badgeText = if (flag.keyCue.isNotBlank()) {
                            "$label · ${flag.keyCue}"
                        } else {
                            label
                        }
                        StatusPillBadge(
                            text = badgeText,
                            containerColor = container,
                            contentColor = content,
                            icon = icon,
                            modifier = Modifier.testTag("phase_journal_entry_sentiment_${entry.id}"),
                        )
                    }
                }
            }

            entry.title?.takeIf { it.isNotBlank() }?.let { headline ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = entry.reflectionText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("phase_journal_edit_${entry.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.phase_journal_edit),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("phase_journal_delete_${entry.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.phase_journal_delete),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
