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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.PhaseJournalSentimentUiState
import com.example.domain.SentimentPolarity
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhaseJournalSentimentCard(
    sentimentState: PhaseJournalSentimentUiState,
    hasEntries: Boolean,
    aiInsightsEnabled: Boolean,
    onToggleAiInsights: (Boolean) -> Unit,
    onAnalyzeSentiment: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors

    CalmSectionCard(
        modifier = modifier.testTag("phase_journal_sentiment_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.phase_journal_sentiment_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            StatusPillBadge(
                text = stringResource(R.string.ai_insights_badge),
                containerColor = extended.lavenderCard,
                contentColor = extended.onLavenderCard,
                icon = Icons.Outlined.AutoAwesome,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.phase_journal_sentiment_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = extended.wellnessTeal,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.phase_journal_sentiment_privacy_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.phase_journal_sentiment_consent_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(end = 12.dp),
            )
            Switch(
                checked = aiInsightsEnabled,
                onCheckedChange = onToggleAiInsights,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("phase_journal_sentiment_opt_in_switch"),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!aiInsightsEnabled) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.lavenderCard.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phase_journal_sentiment_disabled_card"),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = stringResource(R.string.phase_journal_sentiment_disabled_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.phase_journal_sentiment_disabled_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = { onToggleAiInsights(true) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("phase_journal_sentiment_enable_button"),
                    ) {
                        Text(stringResource(R.string.phase_journal_sentiment_enable_cta))
                    }
                }
            }
        } else when (sentimentState) {
            is PhaseJournalSentimentUiState.Idle -> {
                if (!hasEntries) {
                    Text(
                        text = stringResource(R.string.phase_journal_sentiment_need_entries),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("phase_journal_sentiment_empty_hint"),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Button(
                    onClick = onAnalyzeSentiment,
                    enabled = hasEntries,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("phase_journal_sentiment_analyze_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.phase_journal_sentiment_analyze_cta))
                }
            }

            is PhaseJournalSentimentUiState.Loading -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extended.lavenderCard.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phase_journal_sentiment_loading"),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.phase_journal_sentiment_loading),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            is PhaseJournalSentimentUiState.Error -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phase_journal_sentiment_error_card"),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = sentimentState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.testTag("phase_journal_sentiment_error_message"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = onAnalyzeSentiment,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("phase_journal_sentiment_retry_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.ai_insights_retry_cta))
                        }
                    }
                }
            }

            is PhaseJournalSentimentUiState.Success -> {
                val analysis = sentimentState.result
                val (badgeContainer, badgeContent, badgeIcon) = sentimentVisualTokens(analysis.overallPolarity)

                Column(
                    modifier = Modifier.testTag("phase_journal_sentiment_result"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = badgeContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {}
                            .testTag("phase_journal_sentiment_trend_badge"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                StatusPillBadge(
                                    text = sentimentPolarityLabel(analysis.overallPolarity),
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    contentColor = badgeContent,
                                    icon = badgeIcon,
                                )
                                StatusPillBadge(
                                    text = analysis.trendDirection.label,
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    icon = Icons.Outlined.Timeline,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = analysis.trendHeadline,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeContent,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = analysis.trendSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = badgeContent.copy(alpha = 0.92f),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = sentimentState.generatedAtLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeContent.copy(alpha = 0.75f),
                            )
                        }
                    }

                    if (analysis.positiveFlags.isNotEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = extended.wellnessContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {}
                                .testTag("phase_journal_sentiment_positive_flags"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.TrendingUp,
                                        contentDescription = null,
                                        tint = extended.wellnessTeal,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.phase_journal_sentiment_positive_heading),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = extended.onWellnessContainer,
                                    )
                                }
                                analysis.positiveFlags.forEach { flag ->
                                    Text(
                                        text = "• $flag",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extended.onWellnessContainer,
                                    )
                                }
                            }
                        }
                    }

                    if (analysis.negativeFlags.isNotEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {}
                                .testTag("phase_journal_sentiment_negative_flags"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.TrendingDown,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.phase_journal_sentiment_negative_heading),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                                analysis.negativeFlags.forEach { flag ->
                                    Text(
                                        text = "• $flag",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                            }
                        }
                    }

                    if (analysis.supportiveSuggestion.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = extended.lavenderCard.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {}
                                .testTag("phase_journal_sentiment_suggestion"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Spa,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.phase_journal_sentiment_suggestion_heading),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = analysis.supportiveSuggestion,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = analysis.safetyNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    FilledTonalButton(
                        onClick = onAnalyzeSentiment,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("phase_journal_sentiment_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.phase_journal_sentiment_refresh_cta))
                    }
                }
            }
        }
    }
}

@Composable
fun sentimentVisualTokens(polarity: SentimentPolarity): Triple<Color, Color, ImageVector> {
    val extended = CycleCareThemeExtras.colors
    return when (polarity) {
        SentimentPolarity.POSITIVE -> Triple(
            extended.wellnessContainer,
            extended.onWellnessContainer,
            Icons.AutoMirrored.Outlined.TrendingUp,
        )
        SentimentPolarity.NEGATIVE -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.AutoMirrored.Outlined.TrendingDown,
        )
        SentimentPolarity.MIXED -> Triple(
            extended.safetyContainer,
            extended.onSafetyContainer,
            Icons.Outlined.Timeline,
        )
        SentimentPolarity.NEUTRAL -> Triple(
            extended.lavenderCard,
            extended.onLavenderCard,
            Icons.AutoMirrored.Outlined.TrendingFlat,
        )
    }
}

@Composable
fun sentimentPolarityLabel(polarity: SentimentPolarity): String = when (polarity) {
    SentimentPolarity.POSITIVE -> stringResource(R.string.phase_journal_sentiment_flag_positive)
    SentimentPolarity.NEGATIVE -> stringResource(R.string.phase_journal_sentiment_flag_negative)
    SentimentPolarity.MIXED -> stringResource(R.string.phase_journal_sentiment_flag_mixed)
    SentimentPolarity.NEUTRAL -> stringResource(R.string.phase_journal_sentiment_flag_neutral)
}
