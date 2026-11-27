package com.example.features.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.application.OnboardingDraft
import com.example.domain.model.AppLanguage
import com.example.domain.model.CycleRegularity
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleCareSubScreenTopBar
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras

@Composable
fun WelcomeScreen(
    onContinueToOnboarding: () -> Unit,
    onSkipSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = CycleCareThemeExtras.colors
    val primaryColor = MaterialTheme.colorScheme.primary
    val lavenderColor = extended.lavenderCard
    val tealColor = extended.wellnessContainer

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle organic atmosphere at top
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
            ) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(lavenderColor.copy(alpha = 0.85f), lavenderColor.copy(alpha = 0f)),
                        center = Offset(size.width * 0.85f, size.height * 0.25f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.85f, size.height * 0.25f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tealColor.copy(alpha = 0.7f), tealColor.copy(alpha = 0f)),
                        center = Offset(size.width * 0.15f, size.height * 0.55f),
                        radius = size.width * 0.45f,
                    ),
                    radius = size.width * 0.45f,
                    center = Offset(size.width * 0.15f, size.height * 0.55f),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    StatusPillBadge(
                        text = stringResource(R.string.local_storage_badge),
                        containerColor = extended.wellnessContainer,
                        contentColor = extended.onWellnessContainer,
                        icon = Icons.Outlined.Spa,
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = stringResource(R.string.welcome_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.welcome_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.brand_tagline),
                        style = MaterialTheme.typography.titleSmall,
                        color = primaryColor,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    CalmSectionCard(containerColor = MaterialTheme.colorScheme.surface) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = primaryColor,
                            )
                            Text(
                                text = stringResource(R.string.welcome_privacy_card_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val points = listOf(
                            stringResource(R.string.welcome_privacy_point_1),
                            stringResource(R.string.welcome_privacy_point_2),
                            stringResource(R.string.welcome_privacy_point_3),
                            stringResource(R.string.welcome_privacy_point_4),
                        )
                        points.forEach { point ->
                            Row(
                                modifier = Modifier.padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = extended.wellnessTeal,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = point,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Button(
                        onClick = onContinueToOnboarding,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("welcome_get_started_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Text(
                            text = stringResource(R.string.welcome_cta_continue),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onSkipSetup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("welcome_skip_button"),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(
                            text = stringResource(R.string.welcome_cta_skip),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    draft: OnboardingDraft,
    onUpdateDraft: ((OnboardingDraft) -> OnboardingDraft) -> Unit,
    onSelectLanguage: ((AppLanguage) -> Unit)? = null,
    onSaveAndContinue: () -> Unit,
    onSkipAll: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onUpdateDraft { it.copy(remindersOptIn = granted) }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.onboarding_title),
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
                        text = stringResource(R.string.onboarding_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    CalmSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_lmp_label),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { onUpdateDraft { it.copy(lastPeriodStartDate = "") } },
                                modifier = Modifier.testTag("onboarding_lmp_dont_know_button"),
                            ) {
                                Text(stringResource(R.string.onboarding_dont_know))
                            }
                        }
                        OutlinedTextField(
                            value = draft.lastPeriodStartDate,
                            onValueChange = { value -> onUpdateDraft { it.copy(lastPeriodStartDate = value) } },
                            placeholder = { Text(stringResource(R.string.onboarding_lmp_placeholder)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_lmp_input"),
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = draft.cycleLengthDays,
                                onValueChange = { value ->
                                    onUpdateDraft { it.copy(cycleLengthDays = value.filter { ch -> ch.isDigit() }.take(2)) }
                                },
                                label = { Text(stringResource(R.string.onboarding_cycle_length_label)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_cycle_length_input"),
                            )
                            OutlinedTextField(
                                value = draft.periodDurationDays,
                                onValueChange = { value ->
                                    onUpdateDraft { it.copy(periodDurationDays = value.filter { ch -> ch.isDigit() }.take(2)) }
                                },
                                label = { Text(stringResource(R.string.onboarding_period_length_label)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("onboarding_period_length_input"),
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = stringResource(R.string.onboarding_regularity_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CycleRegularity.entries.forEach { regularity ->
                                FilterChip(
                                    selected = draft.regularity == regularity,
                                    onClick = { onUpdateDraft { it.copy(regularity = regularity) } },
                                    label = { Text(regularity.label) },
                                    modifier = Modifier.testTag("regularity_chip_${regularity.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    CalmSectionCard {
                        Text(
                            text = stringResource(R.string.onboarding_language_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.onboarding_language_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = draft.preferredLanguage == lang,
                                    onClick = {
                                        onUpdateDraft { it.copy(preferredLanguage = lang) }
                                        onSelectLanguage?.invoke(lang)
                                    },
                                    label = { Text(lang.displayName) },
                                    modifier = Modifier.testTag("language_chip_${lang.code}"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    CalmSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsNone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.onboarding_reminders_label),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = stringResource(R.string.onboarding_reminders_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = draft.remindersOptIn,
                                onCheckedChange = { checked ->
                                    if (!checked) {
                                        onUpdateDraft { it.copy(remindersOptIn = false) }
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        ) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onUpdateDraft { it.copy(remindersOptIn = true) }
                                    }
                                },
                                modifier = Modifier.testTag("onboarding_reminders_switch"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = onSaveAndContinue,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("onboarding_continue_button"),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.onboarding_cta_save))
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextButton(
                        onClick = onSkipAll,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("onboarding_skip_all_button"),
                    ) {
                        Text(stringResource(R.string.onboarding_cta_skip))
                    }
                }
            }
        }
    }
}
