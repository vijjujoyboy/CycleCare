package com.example.features.insights

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AlertUrgency
import com.example.domain.DetectedSymptomAlert
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras

@Composable
fun HomePatternAlertBanner(
    alerts: List<DetectedSymptomAlert>,
    onReviewGuidance: () -> Unit,
    onAcknowledgeTopAlert: (ruleId: String, fingerprint: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val topAlert = alerts.firstOrNull() ?: return
    val extended = CycleCareThemeExtras.colors

    AnimatedVisibility(visible = true) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = extended.safetyContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = modifier
                .fillMaxWidth()
                .testTag("home_pattern_alert_banner"),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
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
                            imageVector = Icons.Outlined.HealthAndSafety,
                            contentDescription = null,
                            tint = extended.onSafetyContainer,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = stringResource(R.string.pattern_alerts_home_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = extended.onSafetyContainer,
                        )
                    }
                    StatusPillBadge(
                        text = stringResource(R.string.pattern_alerts_badge_active, alerts.size),
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.error,
                        icon = null,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = topAlert.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = extended.onSafetyContainer,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (alerts.size > 1) {
                        "${topAlert.summary} " + stringResource(R.string.pattern_alerts_home_more, alerts.size)
                    } else {
                        "${topAlert.summary} ${topAlert.consultationAdvice}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.onSafetyContainer,
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onReviewGuidance,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_pattern_alert_review_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Text(stringResource(R.string.pattern_alerts_home_cta))
                    }
                    OutlinedButton(
                        onClick = { onAcknowledgeTopAlert(topAlert.rule.name, topAlert.fingerprint) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_pattern_alert_dismiss_button"),
                    ) {
                        Text(stringResource(R.string.pattern_alerts_mark_reviewed))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SymptomPatternAlertsSection(
    activeAlerts: List<DetectedSymptomAlert>,
    dismissedAlerts: List<DetectedSymptomAlert>,
    patternAlertsEnabled: Boolean,
    onAcknowledgeAlert: (ruleId: String, fingerprint: String) -> Unit,
    onRestoreDismissed: () -> Unit,
    onExportForDoctor: () -> Unit,
    onManageNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors

    CalmSectionCard(
        modifier = modifier.testTag("pattern_alerts_section"),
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
                    imageVector = Icons.Outlined.HealthAndSafety,
                    contentDescription = null,
                    tint = if (activeAlerts.isEmpty()) extended.wellnessTeal else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.pattern_alerts_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            StatusPillBadge(
                text = if (activeAlerts.isEmpty()) {
                    stringResource(R.string.pattern_alerts_badge_clear)
                } else {
                    stringResource(R.string.pattern_alerts_badge_active, activeAlerts.size)
                },
                containerColor = if (activeAlerts.isEmpty()) extended.wellnessContainer else extended.safetyContainer,
                contentColor = if (activeAlerts.isEmpty()) extended.onWellnessContainer else extended.onSafetyContainer,
                icon = null,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.pattern_alerts_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (activeAlerts.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.wellnessContainer.copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .testTag("pattern_alerts_empty_card"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = extended.wellnessTeal,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.pattern_alerts_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = extended.onWellnessContainer,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.pattern_alerts_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.onWellnessContainer,
                        )
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                activeAlerts.forEach { alert ->
                    DetectedPatternAlertCard(
                        alert = alert,
                        onAcknowledge = { onAcknowledgeAlert(alert.rule.name, alert.fingerprint) },
                        onExportForDoctor = onExportForDoctor,
                    )
                }
            }
        }

        if (dismissedAlerts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onRestoreDismissed,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pattern_alerts_restore_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.pattern_alerts_restore_dismissed, dismissedAlerts.size))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(6.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = if (patternAlertsEnabled) {
                    stringResource(R.string.pattern_alerts_non_diagnostic_footer)
                } else {
                    "System alert notifications paused — in-app monitoring remains active."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            TextButton(
                onClick = onManageNotifications,
                modifier = Modifier.testTag("pattern_alerts_settings_link"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.pattern_alerts_manage_notifications))
            }
        }
    }
}

@Composable
private fun DetectedPatternAlertCard(
    alert: DetectedSymptomAlert,
    onAcknowledge: () -> Unit,
    onExportForDoctor: () -> Unit,
) {
    val extended = CycleCareThemeExtras.colors
    val ruleTag = alert.rule.name.lowercase()
    val containerColor = if (alert.urgency == AlertUrgency.CONSULT_PROFESSIONAL) {
        extended.safetyContainer
    } else {
        extended.lavenderCard.copy(alpha = 0.7f)
    }
    val contentColor = if (alert.urgency == AlertUrgency.CONSULT_PROFESSIONAL) {
        extended.onSafetyContainer
    } else {
        extended.onLavenderCard
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pattern_alert_card_$ruleTag"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                StatusPillBadge(
                    text = alert.urgency.label,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    contentColor = if (alert.urgency == AlertUrgency.CONSULT_PROFESSIONAL) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    icon = null,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = alert.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
            )

            if (alert.evidenceDates.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                val datesPreview = alert.evidenceDates.takeLast(5).joinToString(", ")
                Text(
                    text = stringResource(R.string.pattern_alerts_evidence_dates, datesPreview),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.85f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .testTag("pattern_alert_consult_$ruleTag"),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MedicalServices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.pattern_alerts_consult_heading),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = alert.consultationAdvice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onExportForDoctor,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pattern_alert_export_$ruleTag"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.pattern_alerts_export_report))
                }
                OutlinedButton(
                    onClick = onAcknowledge,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("pattern_alert_dismiss_$ruleTag"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.pattern_alerts_mark_reviewed))
                }
            }
        }
    }
}
