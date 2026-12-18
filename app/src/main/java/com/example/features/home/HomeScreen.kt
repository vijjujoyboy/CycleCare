package com.example.features.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.application.CycleCareUiState
import com.example.domain.CycleCalculator
import com.example.domain.FertileWindowAlertStatus
import com.example.domain.model.CycleTrackingMode
import com.example.domain.model.DailyHabitCounterType
import com.example.domain.model.SmokingStatus
import com.example.domain.model.SymptomCategory
import com.example.features.insights.HomePatternAlertBanner
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras

@Composable
fun HomeScreen(
    uiState: CycleCareUiState,
    onLogPeriod: () -> Unit,
    onLogSymptoms: () -> Unit,
    onOpenPainRelief: () -> Unit,
    onOpenCalendar: () -> Unit,
    onAdjustHydrationMl: (Int) -> Unit = {},
    onSetHydrationMl: (Int) -> Unit = {},
    onSetWaterGoalMl: (Int) -> Unit = {},
    onAdjustSteps: (Int) -> Unit = {},
    onSetSteps: (Int) -> Unit = {},
    onAdjustRunningMinutes: (Int) -> Unit = {},
    onAdjustStretchingMinutes: (Int) -> Unit = {},
    onAdjustHabitCounter: (DailyHabitCounterType, Int) -> Unit = { _, _ -> },
    onSelectSmokingStatus: (SmokingStatus) -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onEnableFertileWindowAlerts: () -> Unit = onOpenReminders,
    onOpenInsights: () -> Unit = {},
    onOpenMyHealth: () -> Unit = {},
    onOpenPhaseJournal: () -> Unit = {},
    onOpenLifeStageCare: () -> Unit = {},
    onAcknowledgePatternAlert: (ruleId: String, fingerprint: String) -> Unit = { _, _ -> },
    onQuickToggleTodaySymptom: (SymptomCategory) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val themeState = CycleCareThemeExtras.themeState
    val summary = uiState.cycleSummary
    val todayIso = remember(uiState.todayHabitLog.date) {
        uiState.todayHabitLog.date.ifBlank { CycleCalculator.todayIsoLocal() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 18.dp),
    ) {
        ResponsiveScreenContainer {
            // Compact, friendly Header with Avatar, Privacy Pill, 1-Tap Calendar & Theme Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProfileAvatar(
                        profileIcon = uiState.profileIcon,
                        profilePhotoUri = uiState.profilePhotoUri,
                        size = 48.dp,
                        onClick = onOpenMyHealth,
                        modifier = Modifier.testTag("home_profile_avatar"),
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            StatusPillBadge(
                                text = stringResource(R.string.home_on_device_pill),
                                containerColor = extended.lavenderCard,
                                contentColor = extended.onLavenderCard,
                                icon = Icons.Outlined.Lock,
                            )
                        }
                        val greetingText = if (uiState.displayName.isNotBlank()) {
                            stringResource(R.string.home_greeting_named, uiState.displayName)
                        } else {
                            stringResource(R.string.home_greeting)
                        }
                        Text(
                            text = greetingText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("home_greeting_text"),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenCalendar,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_header_calendar_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = stringResource(R.string.nav_calendar),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = themeState.onToggleDarkMode,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_dark_mode_toggle"),
                    ) {
                        Icon(
                            imageVector = if (themeState.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.cd_toggle_dark_mode),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (uiState.trackingMode != CycleTrackingMode.STANDARD) {
                Spacer(modifier = Modifier.height(12.dp))
                LifeStageModeHomeBanner(
                    uiState = uiState,
                    onManage = onOpenLifeStageCare,
                )
            }

            if (uiState.activePatternAlerts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HomePatternAlertBanner(
                    alerts = uiState.activePatternAlerts,
                    onReviewGuidance = onOpenInsights,
                    onAcknowledgeTopAlert = onAcknowledgePatternAlert,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 1. Hero Current Cycle Status + TFLite Upcoming Predictions Card
            HeroCycleDashboardCard(
                uiState = uiState,
                todayIso = todayIso,
                onLogSymptoms = onLogSymptoms,
                onOpenCalendar = onOpenCalendar,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 2. Quick-Log Daily Symptoms + 1-Click Feature Dock
            QuickLogAndFeaturesDock(
                uiState = uiState,
                todayIso = todayIso,
                onLogPeriod = onLogPeriod,
                onLogSymptoms = onLogSymptoms,
                onQuickToggleTodaySymptom = onQuickToggleTodaySymptom,
                onOpenPainRelief = onOpenPainRelief,
                onOpenCalendar = onOpenCalendar,
                onOpenPhaseJournal = onOpenPhaseJournal,
                onOpenInsights = onOpenInsights,
                onOpenReminders = onOpenReminders,
                onOpenLifeStageCare = onOpenLifeStageCare,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Interactive Theme-Based Color Planner
            ThemeColorPlannerCard()

            Spacer(modifier = Modifier.height(16.dp))

            // 4. TFLite Fertility & Ovulation Forecast Alert Card
            FertileForecastDashboardCard(
                uiState = uiState,
                onOpenReminders = onOpenReminders,
                onEnableFertileWindowAlerts = onEnableFertileWindowAlerts,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 5. Monthly Trends Summary
            MonthlyTrendsDashboardCard(
                trends = uiState.monthlyTrends,
                onOpenInsights = onOpenInsights,
                onLogSymptoms = onLogSymptoms,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 6. Hydration & Daily Habits Trackers
            HydrationTrackerWidgetCard(
                habitLog = uiState.todayHabitLog,
                onAdjustHydrationMl = onAdjustHydrationMl,
                onSetHydrationMl = onSetHydrationMl,
                onSetWaterGoalMl = onSetWaterGoalMl,
                onAdjustSteps = onAdjustSteps,
                onSetSteps = onSetSteps,
                onAdjustRunningMinutes = onAdjustRunningMinutes,
                onAdjustHabitCounter = onAdjustHabitCounter,
                smokingStatus = uiState.smokingStatus,
                onSelectSmokingStatus = onSelectSmokingStatus,
            )

            Spacer(modifier = Modifier.height(16.dp))

            PeriodFriendlyHabitsCard(
                habitLog = uiState.todayHabitLog,
                onAdjustSteps = onAdjustSteps,
                onSetSteps = onSetSteps,
                onAdjustRunningMinutes = onAdjustRunningMinutes,
                onAdjustStretchingMinutes = onAdjustStretchingMinutes,
                onAdjustHabitCounter = onAdjustHabitCounter,
                smokingStatus = uiState.smokingStatus,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 7. Medication & Supplement Alerts Summary
            val activeMeds = uiState.reminders.scheduledMedicationReminders
            CalmSectionCard(
                modifier = Modifier.testTag("home_medication_reminders_card"),
                containerColor = extended.lavenderCard,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Medication,
                            contentDescription = null,
                            tint = extended.onLavenderCard,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.home_meds_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = extended.onLavenderCard,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (activeMeds.isEmpty()) {
                                    stringResource(R.string.home_meds_empty)
                                } else {
                                    val nextSpec = activeMeds.first()
                                    stringResource(
                                        R.string.home_meds_active,
                                        activeMeds.size,
                                        "${nextSpec.name} at ${nextSpec.triggerTimeLabel}",
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.onLavenderCard,
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = onOpenReminders,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_medication_reminders_cta"),
                    ) {
                        Text(stringResource(R.string.home_meds_cta))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 8. Phase Journal Quick Reflection Card
            val latestJournal = uiState.phaseJournalEntries.firstOrNull()
            CalmSectionCard(
                modifier = Modifier.testTag("home_phase_journal_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "${stringResource(R.string.home_phase_journal_title)} · ${summary.currentPhase.label}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (latestJournal != null) {
                                    "${latestJournal.date}: ${latestJournal.reflectionText}"
                                } else {
                                    stringResource(R.string.home_phase_journal_empty, summary.currentPhase.label)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = onOpenPhaseJournal,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_phase_journal_cta"),
                    ) {
                        Text(stringResource(R.string.home_phase_journal_cta))
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 9. Recent Symptom Entries & Calendar Shortcut
            SectionHeader(title = stringResource(R.string.home_recent_notes_title))
            Spacer(modifier = Modifier.height(10.dp))

            CalmSectionCard {
                if (uiState.symptoms.isEmpty()) {
                    Text(
                        text = stringResource(R.string.calendar_no_entries),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val recent = uiState.symptoms.take(4)
                    recent.forEachIndexed { index, entry ->
                        val catLabel = runCatching {
                            SymptomCategory.valueOf(entry.symptomCode).label
                        }.getOrDefault(entry.symptomCode)
                        val sev = entry.severity?.let { " ($it/10)" } ?: ""
                        Row(
                            modifier = Modifier.padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${entry.date} · $catLabel$sev",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (index < recent.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = onOpenCalendar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("home_open_calendar_button"),
                ) {
                    Text(stringResource(R.string.nav_calendar))
                }
            }
        }
    }
}

@Composable
private fun FertileForecastDashboardCard(
    uiState: CycleCareUiState,
    onOpenReminders: () -> Unit,
    onEnableFertileWindowAlerts: () -> Unit,
) {
    val extended = CycleCareThemeExtras.colors
    val summary = uiState.cycleSummary
    val fertilePred = summary.prediction
    val fertileAlert = fertilePred.fertileWindowAlert

    CalmSectionCard(
        containerColor = extended.wellnessContainer,
        modifier = Modifier.testTag("home_fertile_alert_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = extended.wellnessTeal,
                )
                Text(
                    text = stringResource(R.string.home_fertility_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = extended.onWellnessContainer,
                )
            }
            if (fertileAlert.status != FertileWindowAlertStatus.NONE) {
                val (alertBg, alertFg) = when (fertileAlert.status) {
                    FertileWindowAlertStatus.PEAK_OVULATION ->
                        MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
                    FertileWindowAlertStatus.ACTIVE ->
                        extended.wellnessTeal to MaterialTheme.colorScheme.surface
                    FertileWindowAlertStatus.APPROACHING ->
                        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                    FertileWindowAlertStatus.UPCOMING, FertileWindowAlertStatus.NONE ->
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f) to extended.onWellnessContainer
                }
                StatusPillBadge(
                    text = fertileAlert.status.badgeLabel,
                    containerColor = alertBg,
                    contentColor = alertFg,
                    icon = null,
                    modifier = Modifier.testTag("home_fertile_alert_badge"),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = summary.estimatedFertileRangeLabel?.let {
                stringResource(R.string.home_fertility_window, it)
            } ?: stringResource(R.string.insights_not_enough_data),
            style = MaterialTheme.typography.titleSmall,
            color = extended.onWellnessContainer,
            fontWeight = FontWeight.SemiBold,
        )
        fertilePred.estimatedOvulationDate?.let { ovDate ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.home_fertile_ovulation_label, ovDate),
                style = MaterialTheme.typography.bodyMedium,
                color = extended.wellnessTeal,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.testTag("home_fertile_ovulation_text"),
            )
        }
        if (fertileAlert.status != FertileWindowAlertStatus.NONE) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_fertile_alert_banner"),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = fertileAlert.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = fertileAlert.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = extended.wellnessTeal,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (uiState.reminders.fertileWindowEnabled) {
                        stringResource(R.string.home_fertile_alert_enabled_badge)
                    } else {
                        stringResource(R.string.home_fertile_alert_section)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = extended.onWellnessContainer,
                )
            }
            FilledTonalButton(
                onClick = {
                    if (uiState.reminders.fertileWindowEnabled) {
                        onOpenReminders()
                    } else {
                        onEnableFertileWindowAlerts()
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("home_fertile_alert_cta"),
            ) {
                Text(
                    text = if (uiState.reminders.fertileWindowEnabled) {
                        stringResource(R.string.home_fertile_alert_manage_cta)
                    } else {
                        stringResource(R.string.home_fertile_alert_enable_cta)
                    },
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_fertility_caution),
            style = MaterialTheme.typography.bodySmall,
            color = extended.onWellnessContainer,
        )
    }
}

@Composable
private fun LifeStageModeHomeBanner(
    uiState: CycleCareUiState,
    onManage: () -> Unit,
) {
    val extended = CycleCareThemeExtras.colors
    val (badgeText, detailText, containerColor, contentColor) = when (uiState.trackingMode) {
        CycleTrackingMode.TRYING_TO_CONCEIVE -> Tuple4(
            stringResource(R.string.home_life_stage_ttc_badge),
            stringResource(R.string.home_life_stage_ttc_note),
            extended.wellnessContainer,
            extended.onWellnessContainer,
        )
        CycleTrackingMode.PREGNANCY -> {
            val milestone = uiState.pregnancyMilestone
            val detail = if (milestone != null) {
                stringResource(
                    R.string.home_life_stage_pregnancy_week,
                    milestone.gestationalWeeks,
                    milestone.gestationalRemainderDays,
                    milestone.trimester,
                    milestone.estimatedDueDateIso,
                )
            } else {
                stringResource(R.string.home_life_stage_pregnancy_setup)
            }
            Tuple4(
                stringResource(R.string.home_life_stage_pregnancy_badge),
                detail,
                extended.lavenderCard,
                extended.onLavenderCard,
            )
        }
        CycleTrackingMode.PERIMENOPAUSE -> Tuple4(
            stringResource(R.string.home_life_stage_perimenopause_badge),
            stringResource(R.string.home_life_stage_perimenopause_note),
            extended.safetyContainer,
            extended.onSafetyContainer,
        )
        CycleTrackingMode.STANDARD -> return
    }

    CalmSectionCard(
        containerColor = containerColor,
        modifier = Modifier.testTag("home_life_stage_banner"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPillBadge(
                    text = badgeText,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    contentColor = contentColor,
                    icon = null,
                )
                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor,
                )
            }
            FilledTonalButton(
                onClick = onManage,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("home_life_stage_manage_button"),
            ) {
                Text(stringResource(R.string.home_life_stage_open_cta))
            }
        }
    }
}

private data class Tuple4<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
