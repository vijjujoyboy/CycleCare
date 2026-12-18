package com.example.features.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.application.CycleCareUiState
import com.example.application.ReminderPreviewState
import com.example.domain.BackupExporter
import com.example.domain.CycleCalculator
import com.example.domain.ExportFormat
import com.example.domain.ImportRestoreMode
import com.example.domain.ReminderSchedulerEngine
import com.example.domain.model.AppLanguage
import com.example.domain.model.CycleRegularity
import com.example.domain.model.ProfileAvatarIcon
import com.example.domain.model.ReminderType
import com.example.domain.model.SmokingStatus
import com.example.infrastructure.notifications.CycleCareNotificationHelper
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.infrastructure.security.AppLockManager
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleCareSubScreenTopBar
import com.example.ui.components.LocalStorageBanner
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.SectionHeader
import com.example.ui.components.toImageVector
import com.example.ui.theme.CycleCareThemeExtras
import com.example.ui.theme.ThemeAppearance
import com.example.ui.theme.ThemePalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyHealthScreen(
    uiState: CycleCareUiState,
    onSetAppearance: (ThemeAppearance) -> Unit,
    onSetPalette: (ThemePalette) -> Unit = {},
    onSelectProfileIcon: (ProfileAvatarIcon) -> Unit = {},
    onPickProfilePhoto: (Uri) -> Unit = {},
    onClearProfilePhoto: () -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectRegularity: (CycleRegularity) -> Unit = {},
    onUpdateCustomCycleDefaults: (Int?, Int?) -> Unit = { _, _ -> },
    onSelectSmokingStatus: (SmokingStatus) -> Unit = {},
    onUpdateDisplayName: (String) -> Unit = {},
    onToggleAiInsightsEnabled: (Boolean) -> Unit = {},
    onOpenOnboarding: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenDeleteAll: () -> Unit,
    onOpenPrivacySafety: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenTermsAndLegal: () -> Unit = {},
    onOpenConnectedHealth: () -> Unit = {},
    onHideInRecentsChanged: (Boolean) -> Unit = {},
    onLockAppNow: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appLockManager = remember(context) { AppLockManager.from(context) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickProfilePhoto(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 20.dp),
    ) {
        ResponsiveScreenContainer {
            Text(
                text = stringResource(R.string.my_health_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(modifier = Modifier.height(14.dp))

            SectionHeader(title = stringResource(R.string.settings_profile_avatar_section))
            Spacer(modifier = Modifier.height(10.dp))

            CalmSectionCard(modifier = Modifier.testTag("profile_avatar_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ProfileAvatar(
                        profileIcon = uiState.profileIcon,
                        profilePhotoUri = uiState.profilePhotoUri,
                        size = 72.dp,
                        modifier = Modifier.testTag("profile_avatar_preview"),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.profilePhotoUri != null) {
                                stringResource(R.string.settings_profile_photo_active)
                            } else {
                                "Icon: ${uiState.profileIcon.label}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("profile_avatar_status"),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_profile_avatar_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("profile_pick_photo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_profile_pick_photo))
                    }
                    if (uiState.profilePhotoUri != null) {
                        OutlinedButton(
                            onClick = onClearProfilePhoto,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("profile_clear_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_profile_remove_photo))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.settings_profile_icons_label),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProfileAvatarIcon.entries.forEach { icon ->
                        val selected = uiState.profilePhotoUri == null && uiState.profileIcon == icon
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectProfileIcon(icon) },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            label = { Text(icon.label) },
                            modifier = Modifier.testTag("profile_icon_${icon.name.lowercase()}"),
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                var displayNameDraft by rememberSaveable(uiState.displayName) {
                    mutableStateOf(uiState.displayName)
                }
                var nameFeedbackMessage by remember { mutableStateOf<String?>(null) }
                val normalizedDraft = CycleCareRepository.normalizeDisplayName(displayNameDraft)
                val savedMsg = stringResource(R.string.settings_profile_name_saved)
                val clearedMsg = stringResource(R.string.settings_profile_name_cleared)

                Text(
                    text = stringResource(R.string.settings_profile_name_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_profile_name_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = displayNameDraft,
                    onValueChange = { raw ->
                        if (raw.length <= CycleCareRepository.MAX_DISPLAY_NAME_LENGTH) {
                            displayNameDraft = raw
                            nameFeedbackMessage = null
                        }
                    },
                    label = { Text(stringResource(R.string.settings_profile_name_label)) },
                    placeholder = { Text(stringResource(R.string.settings_profile_name_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    trailingIcon = {
                        if (displayNameDraft.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    displayNameDraft = ""
                                    onUpdateDisplayName("")
                                    nameFeedbackMessage = clearedMsg
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("profile_clear_name_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.cd_clear_display_name),
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_display_name_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            onUpdateDisplayName(normalizedDraft)
                            displayNameDraft = normalizedDraft
                            nameFeedbackMessage = if (normalizedDraft.isEmpty()) clearedMsg else savedMsg
                        },
                        enabled = normalizedDraft != uiState.displayName,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("profile_save_name_button"),
                    ) {
                        Text(stringResource(R.string.settings_profile_name_save))
                    }
                    if (!nameFeedbackMessage.isNullOrBlank()) {
                        Text(
                            text = nameFeedbackMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("profile_name_saved_status"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            SectionHeader(title = stringResource(R.string.settings_profile_section))
            Spacer(modifier = Modifier.height(10.dp))

            CalmSectionCard {
                Text(
                    text = stringResource(R.string.settings_appearance_label),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_appearance_night_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = uiState.themeAppearance == ThemeAppearance.SYSTEM,
                        onClick = { onSetAppearance(ThemeAppearance.SYSTEM) },
                        label = { Text(stringResource(R.string.settings_theme_system)) },
                        modifier = Modifier.testTag("theme_chip_system"),
                    )
                    FilterChip(
                        selected = uiState.themeAppearance == ThemeAppearance.LIGHT,
                        onClick = { onSetAppearance(ThemeAppearance.LIGHT) },
                        label = { Text(stringResource(R.string.settings_theme_light)) },
                        modifier = Modifier.testTag("theme_chip_light"),
                    )
                    FilterChip(
                        selected = uiState.themeAppearance == ThemeAppearance.DARK,
                        onClick = { onSetAppearance(ThemeAppearance.DARK) },
                        label = { Text(stringResource(R.string.settings_theme_dark)) },
                        modifier = Modifier.testTag("theme_chip_dark"),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.settings_color_theme_label),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_color_theme_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_palette_section"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ThemePalette.entries.forEach { palette ->
                        val isSelected = uiState.themePalette == palette
                        ThemePaletteSwatchCard(
                            palette = palette,
                            selected = isSelected,
                            onClick = { onSetPalette(palette) },
                            modifier = Modifier.testTag("theme_palette_${palette.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.settings_language_label),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = uiState.preferredLanguage == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(lang.displayName) },
                            modifier = Modifier.testTag("settings_lang_${lang.code}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.settings_cycle_pattern_label),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_cycle_pattern_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CycleRegularity.entries.forEach { regularity ->
                        FilterChip(
                            selected = uiState.cycleRegularity == regularity,
                            onClick = { onSelectRegularity(regularity) },
                            label = { Text(regularity.label) },
                            modifier = Modifier.testTag("settings_regularity_${regularity.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                var cycleLengthDraft by rememberSaveable(uiState.typicalCycleLengthDays) {
                    mutableStateOf(uiState.typicalCycleLengthDays?.toString().orEmpty())
                }
                var periodDurationDraft by rememberSaveable(uiState.typicalPeriodDurationDays) {
                    mutableStateOf(uiState.typicalPeriodDurationDays?.toString().orEmpty())
                }
                var cycleDefaultsError by remember { mutableStateOf<String?>(null) }
                var cycleDefaultsStatus by remember { mutableStateOf<String?>(null) }
                val invalidCycleMsg = stringResource(R.string.settings_cycle_length_error)
                val invalidPeriodMsg = stringResource(R.string.settings_period_duration_error)
                val defaultsSavedMsg = stringResource(R.string.settings_cycle_defaults_saved)
                val defaultsResetMsg = stringResource(R.string.settings_cycle_defaults_reset_msg)

                Text(
                    text = stringResource(R.string.settings_cycle_defaults_label),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_cycle_defaults_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = cycleLengthDraft,
                        onValueChange = { raw ->
                            cycleLengthDraft = raw.filter { ch -> ch.isDigit() }.take(2)
                            cycleDefaultsError = null
                            cycleDefaultsStatus = null
                        },
                        label = { Text(stringResource(R.string.settings_cycle_length_label)) },
                        placeholder = { Text(stringResource(R.string.settings_cycle_length_placeholder)) },
                        supportingText = { Text(stringResource(R.string.settings_cycle_length_hint)) },
                        isError = cycleDefaultsError == invalidCycleMsg,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_cycle_length_input"),
                    )
                    OutlinedTextField(
                        value = periodDurationDraft,
                        onValueChange = { raw ->
                            periodDurationDraft = raw.filter { ch -> ch.isDigit() }.take(2)
                            cycleDefaultsError = null
                            cycleDefaultsStatus = null
                        },
                        label = { Text(stringResource(R.string.settings_period_duration_label)) },
                        placeholder = { Text(stringResource(R.string.settings_period_duration_placeholder)) },
                        supportingText = { Text(stringResource(R.string.settings_period_duration_hint)) },
                        isError = cycleDefaultsError == invalidPeriodMsg,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_period_duration_input"),
                    )
                }
                if (!cycleDefaultsError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = cycleDefaultsError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("settings_cycle_defaults_error"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val parsedCycleInput = cycleLengthDraft.toIntOrNull()
                val parsedPeriodInput = periodDurationDraft.toIntOrNull()
                val hasUnsavedDefaultChanges = (cycleLengthDraft.isNotBlank() || periodDurationDraft.isNotBlank()) &&
                    (parsedCycleInput != uiState.typicalCycleLengthDays || parsedPeriodInput != uiState.typicalPeriodDurationDays)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            val cycleVal = if (cycleLengthDraft.isBlank()) {
                                null
                            } else {
                                parsedCycleInput?.takeIf {
                                    it in CycleCareRepository.MIN_CYCLE_LENGTH_DAYS..CycleCareRepository.MAX_CYCLE_LENGTH_DAYS
                                } ?: run {
                                    cycleDefaultsError = invalidCycleMsg
                                    cycleDefaultsStatus = null
                                    return@FilledTonalButton
                                }
                            }
                            val periodVal = if (periodDurationDraft.isBlank()) {
                                null
                            } else {
                                parsedPeriodInput?.takeIf {
                                    it in CycleCareRepository.MIN_PERIOD_DURATION_DAYS..CycleCareRepository.MAX_PERIOD_DURATION_DAYS
                                } ?: run {
                                    cycleDefaultsError = invalidPeriodMsg
                                    cycleDefaultsStatus = null
                                    return@FilledTonalButton
                                }
                            }
                            onUpdateCustomCycleDefaults(cycleVal, periodVal)
                            cycleDefaultsError = null
                            cycleDefaultsStatus = defaultsSavedMsg
                        },
                        enabled = hasUnsavedDefaultChanges,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_save_cycle_defaults_button"),
                    ) {
                        Text(stringResource(R.string.settings_cycle_defaults_save))
                    }
                    if (uiState.typicalCycleLengthDays != null || uiState.typicalPeriodDurationDays != null) {
                        OutlinedButton(
                            onClick = {
                                cycleLengthDraft = ""
                                periodDurationDraft = ""
                                cycleDefaultsError = null
                                onUpdateCustomCycleDefaults(null, null)
                                cycleDefaultsStatus = defaultsResetMsg
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_reset_cycle_defaults_button"),
                        ) {
                            Text(stringResource(R.string.settings_cycle_defaults_reset))
                        }
                    }
                }
                if (!cycleDefaultsStatus.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = cycleDefaultsStatus!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("settings_cycle_defaults_status"),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.settings_smoking_label),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_smoking_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        SmokingStatus.NON_SMOKER,
                        SmokingStatus.SMOKER,
                        SmokingStatus.UNSPECIFIED,
                    ).forEach { status ->
                        FilterChip(
                            selected = uiState.smokingStatus == status,
                            onClick = { onSelectSmokingStatus(status) },
                            label = { Text(status.label) },
                            modifier = Modifier.testTag("settings_smoking_${status.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(10.dp))

                SettingsRowItem(
                    title = stringResource(R.string.settings_edit_onboarding),
                    subtitle = stringResource(R.string.onboarding_subtitle),
                    icon = Icons.Outlined.Tune,
                    onClick = onOpenOnboarding,
                    modifier = Modifier.testTag("settings_onboarding_row"),
                )
                SettingsRowItem(
                    title = stringResource(R.string.settings_reminders_item),
                    subtitle = stringResource(R.string.settings_reminders_sub),
                    icon = Icons.Outlined.NotificationsNone,
                    onClick = onOpenReminders,
                    modifier = Modifier.testTag("settings_reminders_row"),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            SectionHeader(title = stringResource(R.string.settings_privacy_section))
            Spacer(modifier = Modifier.height(10.dp))

            CalmSectionCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.settings_storage_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.settings_storage_value),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.settings_ai_insights_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(R.string.settings_ai_insights_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = uiState.aiInsightsEnabled,
                        onCheckedChange = onToggleAiInsightsEnabled,
                        modifier = Modifier.testTag("settings_ai_insights_switch"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AppLockSettingsCard(
                appLockManager = appLockManager,
                onHideInRecentsChanged = onHideInRecentsChanged,
                onLockAppNow = onLockAppNow,
            )

            Spacer(modifier = Modifier.height(14.dp))

            CalmSectionCard {
                SettingsRowItem(
                    title = stringResource(R.string.settings_connected_health_title),
                    subtitle = stringResource(R.string.settings_connected_health_sub),
                    icon = Icons.Outlined.HealthAndSafety,
                    onClick = onOpenConnectedHealth,
                    modifier = Modifier.testTag("settings_connected_health_row"),
                )
                SettingsRowItem(
                    title = stringResource(R.string.settings_export_backup),
                    subtitle = stringResource(R.string.settings_export_sub),
                    icon = Icons.Outlined.Download,
                    onClick = onOpenExport,
                    modifier = Modifier.testTag("settings_export_row"),
                )
                SettingsRowItem(
                    title = stringResource(R.string.settings_import_backup),
                    subtitle = stringResource(R.string.settings_import_sub),
                    icon = Icons.Outlined.UploadFile,
                    onClick = onOpenImport,
                    modifier = Modifier.testTag("settings_import_row"),
                )
                SettingsRowItem(
                    title = stringResource(R.string.settings_privacy_safety),
                    subtitle = stringResource(R.string.privacy_section_title),
                    icon = Icons.Outlined.Shield,
                    onClick = onOpenPrivacySafety,
                    modifier = Modifier.testTag("settings_privacy_safety_row"),
                )
                SettingsRowItem(
                    title = stringResource(R.string.settings_privacy_policy),
                    subtitle = stringResource(R.string.settings_privacy_policy_sub),
                    icon = Icons.Outlined.VerifiedUser,
                    onClick = onOpenPrivacyPolicy,
                    modifier = Modifier.testTag("settings_privacy_policy_row"),
                )
                SettingsRowItem(
                    title = stringResource(R.string.settings_terms_legal),
                    subtitle = stringResource(R.string.settings_terms_legal_sub),
                    icon = Icons.Outlined.Gavel,
                    onClick = onOpenTermsAndLegal,
                    modifier = Modifier.testTag("settings_terms_legal_row"),
                )
                SettingsRowItem(
                    title = stringResource(R.string.settings_delete_all),
                    subtitle = stringResource(R.string.delete_warning),
                    icon = Icons.Outlined.DeleteForever,
                    onClick = onOpenDeleteAll,
                    isDestructive = true,
                    modifier = Modifier.testTag("settings_delete_all_row"),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            AboutAndContactCard()
        }
    }
}

@Composable
private fun ThemePaletteSwatchCard(
    palette: ThemePalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(palette.swatchBackground, CircleShape),
                )
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(palette.swatchPrimary, CircleShape),
                )
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(palette.swatchSecondary, CircleShape),
                )
            }
            Column {
                Text(
                    text = palette.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = palette.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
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
fun ReminderSettingsScreen(
    reminders: ReminderPreviewState,
    onToggleReminder: (ReminderType, Boolean) -> Unit,
    onSelectReminderTime: (String) -> Unit = {},
    onSelectLeadDays: (Int) -> Unit = {},
    onToggleDiscreet: (Boolean) -> Unit = {},
    onAddMedicationReminder: (name: String, note: String, time: String) -> Unit = { _, _, _ -> },
    onToggleMedicationReminder: (id: String, enabled: Boolean) -> Unit = { _, _ -> },
    onDeleteMedicationReminder: (id: String) -> Unit = {},
    onTogglePatternAlerts: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val extended = CycleCareThemeExtras.colors
    var permissionGranted by remember {
        mutableStateOf(CycleCareNotificationHelper.hasNotificationPermission(context))
    }
    var permissionDeniedExplicitly by remember { mutableStateOf(false) }
    var pendingPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var testNotificationFeedback by remember { mutableStateOf<String?>(null) }
    val testSentMessage = stringResource(R.string.reminders_test_sent_feedback)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionGranted = granted && CycleCareNotificationHelper.hasNotificationPermission(context)
        permissionDeniedExplicitly = !granted
        if (granted) {
            pendingPermissionAction?.invoke()
        }
        pendingPermissionAction = null
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingPermissionAction = action
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            permissionGranted = CycleCareNotificationHelper.hasNotificationPermission(context)
            action()
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.reminders_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    LocalStorageBanner(message = stringResource(R.string.reminders_local_note))
                    Spacer(modifier = Modifier.height(14.dp))

                    if (!permissionGranted) {
                        CalmSectionCard(
                            containerColor = extended.safetyContainer,
                            modifier = Modifier.testTag("reminder_permission_card"),
                        ) {
                            Text(
                                text = stringResource(R.string.reminders_permission_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = extended.onSafetyContainer,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.reminders_permission_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.onSafetyContainer,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionDeniedExplicitly) {
                                    Button(
                                        onClick = {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        },
                                        modifier = Modifier.testTag("reminder_permission_grant_button"),
                                    ) {
                                        Text(stringResource(R.string.reminders_permission_grant_cta))
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            runCatching { context.startActivity(settingsIntent) }
                                        },
                                        modifier = Modifier.testTag("reminder_permission_settings_button"),
                                    ) {
                                        Text(stringResource(R.string.reminders_permission_settings_cta))
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    } else {
                        CalmSectionCard(
                            containerColor = extended.wellnessContainer,
                            modifier = Modifier.testTag("reminder_permission_granted_card"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = extended.wellnessTeal,
                                )
                                Text(
                                    text = stringResource(R.string.reminders_permission_granted),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extended.onWellnessContainer,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    CalmSectionCard(containerColor = extended.lavenderCard) {
                        Text(
                            text = stringResource(R.string.reminders_discreet_preview_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (reminders.discreetLockScreen) {
                                stringResource(R.string.reminders_discreet_preview_body)
                            } else {
                                stringResource(R.string.reminders_discreet_unlocked_preview_body)
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    CalmSectionCard {
                        ReminderToggleRow(
                            title = stringResource(R.string.reminders_symptom_checkin),
                            subtitle = stringResource(R.string.reminders_symptom_checkin_sub),
                            checked = reminders.symptomCheckInEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    runWithNotificationPermission {
                                        onToggleReminder(ReminderType.SYMPTOM_CHECKIN, true)
                                    }
                                } else {
                                    onToggleReminder(ReminderType.SYMPTOM_CHECKIN, false)
                                }
                            },
                            tag = "reminder_symptom_checkin_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReminderToggleRow(
                            title = stringResource(R.string.reminders_cycle_checkin),
                            subtitle = stringResource(R.string.reminders_cycle_checkin_sub),
                            checked = reminders.cycleCheckInEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    runWithNotificationPermission {
                                        onToggleReminder(ReminderType.CYCLE_CHECKIN, true)
                                    }
                                } else {
                                    onToggleReminder(ReminderType.CYCLE_CHECKIN, false)
                                }
                            },
                            tag = "reminder_cycle_checkin_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReminderToggleRow(
                            title = stringResource(R.string.reminders_expected_period),
                            subtitle = stringResource(R.string.reminders_expected_period_sub),
                            checked = reminders.expectedPeriodEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    runWithNotificationPermission {
                                        onToggleReminder(ReminderType.EXPECTED_PERIOD, true)
                                    }
                                } else {
                                    onToggleReminder(ReminderType.EXPECTED_PERIOD, false)
                                }
                            },
                            tag = "reminder_expected_period_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReminderToggleRow(
                            title = stringResource(R.string.reminders_fertile_window),
                            subtitle = stringResource(R.string.reminders_fertile_window_sub),
                            checked = reminders.fertileWindowEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    runWithNotificationPermission {
                                        onToggleReminder(ReminderType.FERTILE_WINDOW, true)
                                    }
                                } else {
                                    onToggleReminder(ReminderType.FERTILE_WINDOW, false)
                                }
                            },
                            tag = "reminder_fertile_window_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReminderToggleRow(
                            title = stringResource(R.string.reminders_pattern_alerts),
                            subtitle = stringResource(R.string.reminders_pattern_alerts_sub),
                            checked = reminders.patternAlertsEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    runWithNotificationPermission {
                                        onTogglePatternAlerts(true)
                                    }
                                } else {
                                    onTogglePatternAlerts(false)
                                }
                            },
                            tag = "reminder_pattern_alerts_switch",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ReminderToggleRow(
                            title = stringResource(R.string.reminders_discreet_toggle_title),
                            subtitle = stringResource(R.string.reminders_discreet_toggle_sub),
                            checked = reminders.discreetLockScreen,
                            onCheckedChange = onToggleDiscreet,
                            tag = "reminder_discreet_switch",
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    CalmSectionCard {
                        Text(
                            text = stringResource(R.string.reminders_time_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val timeOptions = listOf("08:00", "09:00", "14:00", "20:00", "21:30")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            timeOptions.forEach { time ->
                                FilterChip(
                                    selected = reminders.localTime == time,
                                    onClick = { onSelectReminderTime(time) },
                                    label = { Text(time) },
                                    modifier = Modifier.testTag("reminder_time_${time.replace(":", "_")}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.reminders_lead_days_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val leadOptions = listOf(1, 2, 3, 5)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            leadOptions.forEach { days ->
                                FilterChip(
                                    selected = reminders.expectedPeriodLeadDays == days,
                                    onClick = { onSelectLeadDays(days) },
                                    label = { Text(stringResource(R.string.reminders_lead_days_chip, days)) },
                                    modifier = Modifier.testTag("reminder_lead_$days"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    CalmSectionCard(modifier = Modifier.testTag("reminder_schedule_card")) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.reminders_schedule_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (reminders.scheduledReminders.isEmpty()) {
                            Text(
                                text = stringResource(R.string.reminders_schedule_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            reminders.scheduledReminders.forEachIndexed { idx, spec ->
                                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                    Text(
                                        text = "${spec.title} · ${spec.triggerIsoDate} at ${spec.triggerTimeLabel}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    spec.phaseLabel?.let { phase ->
                                        Text(
                                            text = phase,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = extended.wellnessTeal,
                                        )
                                    }
                                    Text(
                                        text = spec.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (idx < reminders.scheduledReminders.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = {
                                runWithNotificationPermission {
                                    val sent = CycleCareNotificationHelper.showReminderNotification(
                                        context = context,
                                        type = ReminderType.SYMPTOM_CHECKIN,
                                        title = "Daily symptom check-in",
                                        body = "Take a quiet moment to log cramps, mood, fatigue, or flow locally in CycleCare.",
                                        discreetEnabled = reminders.discreetLockScreen,
                                        targetRoute = ReminderSchedulerEngine.ROUTE_SYMPTOM_SHEET,
                                    )
                                    testNotificationFeedback = if (sent) {
                                        testSentMessage
                                    } else {
                                        "Enable notifications in Android settings to preview alerts."
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reminder_test_notification_button"),
                        ) {
                            Text(stringResource(R.string.reminders_test_button))
                        }
                        testNotificationFeedback?.let { msg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("reminder_test_feedback"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Medication & supplement daily reminder alerts
                    var medName by remember { mutableStateOf("") }
                    var medNote by remember { mutableStateOf("") }
                    var selectedMedTime by remember { mutableStateOf("09:00") }
                    var customMedTime by remember { mutableStateOf("") }
                    val timeRegex = remember { Regex("""^([01]\d|2[0-3]):[0-5]\d$""") }
                    val effectiveMedTime = customMedTime.trim().takeIf { it.isNotEmpty() } ?: selectedMedTime
                    val isMedTimeValid = timeRegex.matches(effectiveMedTime)

                    CalmSectionCard(modifier = Modifier.testTag("medication_reminders_section")) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Medication,
                                contentDescription = null,
                                tint = extended.wellnessTeal,
                            )
                            Text(
                                text = stringResource(R.string.meds_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.meds_section_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        val presets = listOf("Iron", "Magnesium", "Vitamin D", "Pain reliever")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            presets.forEach { preset ->
                                val slug = preset.lowercase().replace(" ", "_")
                                FilterChip(
                                    selected = medName.equals(preset, ignoreCase = true),
                                    onClick = { medName = preset },
                                    label = { Text(preset) },
                                    modifier = Modifier.testTag("med_preset_$slug"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = medName,
                            onValueChange = { medName = it },
                            label = { Text(stringResource(R.string.meds_name_label)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("medication_name_input"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = medNote,
                            onValueChange = { medNote = it },
                            label = { Text(stringResource(R.string.meds_note_label)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("medication_note_input"),
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.meds_time_label),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val medTimes = listOf("08:00", "09:00", "13:00", "20:00", "21:30")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            medTimes.forEach { t ->
                                FilterChip(
                                    selected = customMedTime.isBlank() && selectedMedTime == t,
                                    onClick = {
                                        selectedMedTime = t
                                        customMedTime = ""
                                    },
                                    label = { Text(t) },
                                    modifier = Modifier.testTag("medication_time_${t.replace(":", "_")}"),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = customMedTime,
                            onValueChange = { customMedTime = it },
                            label = { Text(stringResource(R.string.meds_custom_time_label)) },
                            placeholder = { Text("07:30") },
                            singleLine = true,
                            isError = customMedTime.isNotBlank() && !isMedTimeValid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("medication_custom_time_input"),
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val trimmedName = medName.trim()
                                val trimmedNote = medNote.trim()
                                if (trimmedName.isNotEmpty() && isMedTimeValid) {
                                    runWithNotificationPermission {
                                        onAddMedicationReminder(trimmedName, trimmedNote, effectiveMedTime)
                                        medName = ""
                                        medNote = ""
                                        customMedTime = ""
                                    }
                                }
                            },
                            enabled = medName.isNotBlank() && isMedTimeValid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("medication_add_button"),
                        ) {
                            Text(stringResource(R.string.meds_add_cta))
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        if (reminders.medicationReminders.isEmpty()) {
                            Text(
                                text = stringResource(R.string.meds_empty_list),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("medication_empty_state"),
                            )
                        } else {
                            reminders.medicationReminders.forEachIndexed { index, med ->
                                val scheduledSpec = reminders.scheduledMedicationReminders
                                    .firstOrNull { it.medicationId == med.id }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("medication_item_${med.id}"),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = "${med.name} · ${med.localTime}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                if (med.dosageOrNote.isNotBlank()) {
                                                    Text(
                                                        text = med.dosageOrNote,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(
                                                    text = if (med.enabled && scheduledSpec != null) {
                                                        "Next alert: ${scheduledSpec.triggerIsoDate} at ${scheduledSpec.triggerTimeLabel}"
                                                    } else if (med.enabled) {
                                                        "Daily at ${med.localTime}"
                                                    } else {
                                                        "Paused"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (med.enabled) extended.wellnessTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(
                                                checked = med.enabled,
                                                onCheckedChange = { enable ->
                                                    if (enable) {
                                                        runWithNotificationPermission {
                                                            onToggleMedicationReminder(med.id, true)
                                                        }
                                                    } else {
                                                        onToggleMedicationReminder(med.id, false)
                                                    }
                                                },
                                                modifier = Modifier.testTag("medication_toggle_${med.id}"),
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    runWithNotificationPermission {
                                                        val bodyText = if (med.dosageOrNote.isNotBlank()) {
                                                            "${med.name} (${med.dosageOrNote}) — scheduled for ${med.localTime}."
                                                        } else {
                                                            "${med.name} — scheduled for ${med.localTime}."
                                                        }
                                                        val sent = CycleCareNotificationHelper.showMedicationNotification(
                                                            context = context,
                                                            medicationId = med.id,
                                                            title = "Reminder: ${med.name}",
                                                            body = bodyText,
                                                            discreetEnabled = reminders.discreetLockScreen,
                                                        )
                                                        testNotificationFeedback = if (sent) {
                                                            testSentMessage
                                                        } else {
                                                            "Enable notifications in Android settings to preview alerts."
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.testTag("medication_test_${med.id}"),
                                            ) {
                                                Text("Test alert")
                                            }
                                            IconButton(
                                                onClick = { onDeleteMedicationReminder(med.id) },
                                                modifier = Modifier.testTag("medication_delete_${med.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete ${med.name} reminder",
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (index < reminders.medicationReminders.lastIndex) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.meds_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportBackupScreen(
    uiState: CycleCareUiState,
    onSelectFormat: (ExportFormat) -> Unit,
    onUpdatePassphrase: (String) -> Unit = {},
    onUpdateConfirmPassphrase: (String) -> Unit = {},
    onExportToUri: (Uri, String, ExportFormat) -> Unit,
    onExportCancelled: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val extended = CycleCareThemeExtras.colors
    val selectedFormat = uiState.exportDraft.selectedFormat
    val passphrase = uiState.exportDraft.passphrase
    val confirmPassphrase = uiState.exportDraft.confirmPassphrase
    val isPassphraseValid = passphrase.length >= 6 && passphrase == confirmPassphrase
    val todayIso = remember { CycleCalculator.todayIsoLocal() }
    val summary = remember(
        uiState.periods,
        uiState.periodDayLogs,
        uiState.symptoms,
        uiState.painLogs,
        uiState.remedySessions,
        uiState.dailyHabitLogs,
        uiState.medicationReminders,
        uiState.dailyCheckIns,
        uiState.phaseJournalEntries,
        uiState.fertilityObservations,
        uiState.healthRecords,
        uiState.pregnancyCheckIns,
        uiState.perimenopauseLogs,
    ) {
        BackupExporter.summarize(
            periods = uiState.periods,
            dayLogs = uiState.periodDayLogs,
            symptoms = uiState.symptoms,
            painLogs = uiState.painLogs,
            remedySessions = uiState.remedySessions,
            dailyHabitLogs = uiState.dailyHabitLogs,
            medicationReminders = uiState.medicationReminders,
            dailyCheckIns = uiState.dailyCheckIns,
            phaseJournalEntries = uiState.phaseJournalEntries,
            fertilityObservations = uiState.fertilityObservations,
            healthRecords = uiState.healthRecords,
            pregnancyCheckIns = uiState.pregnancyCheckIns,
            perimenopauseLogs = uiState.perimenopauseLogs,
        )
    }
    val previewText = remember(
        selectedFormat,
        uiState.periods,
        uiState.periodDayLogs,
        uiState.symptoms,
        uiState.painLogs,
        uiState.remedySessions,
        uiState.dailyHabitLogs,
        uiState.medicationReminders,
        uiState.dailyCheckIns,
        uiState.reminders.rawSettings,
        uiState.phaseJournalEntries,
        uiState.fertilityObservations,
        uiState.healthRecords,
        uiState.pregnancyCheckIns,
        uiState.perimenopauseLogs,
        uiState.preferredLanguage,
        uiState.onboardingDraft,
        uiState.cycleRegularity,
        uiState.typicalCycleLengthDays,
        uiState.typicalPeriodDurationDays,
        uiState.themeAppearance,
        uiState.themePalette,
        uiState.profileIcon,
        uiState.patternAlertsEnabled,
        uiState.aiInsightsEnabled,
        uiState.trackingMode,
        uiState.pregnancyLmpDate,
        uiState.pregnancyDueDate,
        uiState.smokingStatus,
    ) {
        val fullPayload = BackupExporter.buildPayload(
            format = selectedFormat,
            periods = uiState.periods,
            dayLogs = uiState.periodDayLogs,
            symptoms = uiState.symptoms,
            painLogs = uiState.painLogs,
            remedySessions = uiState.remedySessions,
            preferredLanguageCode = uiState.preferredLanguage.code,
            typicalCycleLengthDays = uiState.typicalCycleLengthDays ?: uiState.onboardingDraft.cycleLengthDays.toIntOrNull(),
            typicalPeriodDurationDays = uiState.typicalPeriodDurationDays ?: uiState.onboardingDraft.periodDurationDays.toIntOrNull(),
            regularity = uiState.cycleRegularity,
            exportedDateIso = todayIso,
            dailyHabitLogs = uiState.dailyHabitLogs,
            medicationReminders = uiState.medicationReminders,
            dailyCheckIns = uiState.dailyCheckIns,
            reminderSettings = uiState.reminders.rawSettings,
            themeAppearance = uiState.themeAppearance,
            themePalette = uiState.themePalette,
            profileIcon = uiState.profileIcon,
            patternAlertsEnabled = uiState.patternAlertsEnabled,
            aiInsightsEnabled = uiState.aiInsightsEnabled,
            passphrase = "",
            phaseJournalEntries = uiState.phaseJournalEntries,
            trackingMode = uiState.trackingMode,
            pregnancyLmpDate = uiState.pregnancyLmpDate,
            pregnancyDueDate = uiState.pregnancyDueDate,
            fertilityObservations = uiState.fertilityObservations,
            healthRecords = uiState.healthRecords,
            pregnancyCheckIns = uiState.pregnancyCheckIns,
            perimenopauseLogs = uiState.perimenopauseLogs,
            smokingStatus = uiState.smokingStatus,
        )
        BackupExporter.buildPreview(fullPayload, maxLines = 10)
    }

    val cancelledMessage = stringResource(R.string.export_cancelled_feedback)

    fun resolveDisplayName(uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback
    }

    val encryptedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.ENCRYPTED.mimeType),
    ) { uri ->
        if (uri != null) {
            val fallbackName = BackupExporter.suggestedFileName(ExportFormat.ENCRYPTED, todayIso)
            onExportToUri(uri, resolveDisplayName(uri, fallbackName), ExportFormat.ENCRYPTED)
        } else {
            onExportCancelled(cancelledMessage)
        }
    }

    val jsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.JSON.mimeType),
    ) { uri ->
        if (uri != null) {
            val fallbackName = BackupExporter.suggestedFileName(ExportFormat.JSON, todayIso)
            onExportToUri(uri, resolveDisplayName(uri, fallbackName), ExportFormat.JSON)
        } else {
            onExportCancelled(cancelledMessage)
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType),
    ) { uri ->
        if (uri != null) {
            val fallbackName = BackupExporter.suggestedFileName(ExportFormat.CSV, todayIso)
            onExportToUri(uri, resolveDisplayName(uri, fallbackName), ExportFormat.CSV)
        } else {
            onExportCancelled(cancelledMessage)
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.export_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    LocalStorageBanner(message = stringResource(R.string.export_local_notice))
                    Spacer(modifier = Modifier.height(16.dp))

                    CalmSectionCard(modifier = Modifier.testTag("export_summary_card")) {
                        Text(
                            text = stringResource(R.string.export_summary_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                R.string.export_summary_counts,
                                summary.periodCount,
                                summary.dayLogCount + summary.dailyCheckInCount,
                                summary.symptomCount,
                                summary.painLogCount + summary.remedySessionCount + summary.habitLogCount + summary.medicationReminderCount,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                        val lifeStageAndJournalCount = summary.phaseJournalEntryCount +
                            summary.fertilityObservationCount +
                            summary.healthRecordCount +
                            summary.pregnancyCheckInCount +
                            summary.perimenopauseLogCount
                        if (lifeStageAndJournalCount > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    R.string.export_summary_lifestage_counts,
                                    lifeStageAndJournalCount,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.testTag("export_lifestage_summary_counts"),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.export_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    CalmSectionCard {
                        Text(
                            text = stringResource(R.string.export_format_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = selectedFormat == ExportFormat.ENCRYPTED,
                                onClick = { onSelectFormat(ExportFormat.ENCRYPTED) },
                                label = { Text(ExportFormat.ENCRYPTED.label) },
                                modifier = Modifier.testTag("export_format_encrypted"),
                            )
                            FilterChip(
                                selected = selectedFormat == ExportFormat.JSON,
                                onClick = { onSelectFormat(ExportFormat.JSON) },
                                label = { Text(ExportFormat.JSON.label) },
                                modifier = Modifier.testTag("export_format_json"),
                            )
                            FilterChip(
                                selected = selectedFormat == ExportFormat.CSV,
                                onClick = { onSelectFormat(ExportFormat.CSV) },
                                label = { Text(ExportFormat.CSV.label) },
                                modifier = Modifier.testTag("export_format_csv"),
                            )
                        }

                        if (selectedFormat == ExportFormat.ENCRYPTED) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = extended.safetyContainer,
                                border = BorderStroke(1.dp, extended.safetyAccent.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_passphrase_warning"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = extended.safetyAccent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.export_passphrase_warning),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extended.onSafetyContainer,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = passphrase,
                                onValueChange = onUpdatePassphrase,
                                label = { Text(stringResource(R.string.export_passphrase_label)) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Key,
                                        contentDescription = null,
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_passphrase_input"),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            val mismatch = confirmPassphrase.isNotEmpty() && passphrase != confirmPassphrase
                            OutlinedTextField(
                                value = confirmPassphrase,
                                onValueChange = onUpdateConfirmPassphrase,
                                label = { Text(stringResource(R.string.export_confirm_passphrase_label)) },
                                singleLine = true,
                                isError = mismatch,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_confirm_passphrase_input"),
                            )
                            if (mismatch) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.export_passphrase_mismatch),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        if (summary.totalRecordCount == 0) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.export_empty_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("export_empty_notice"),
                            )
                        } else {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.export_preview_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("export_preview_card"),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text(
                                    text = previewText,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        uiState.exportDraft.statusMessage?.let { status ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = extended.wellnessContainer,
                            ) {
                                Text(
                                    text = status,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extended.onWellnessContainer,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .testTag("export_status_banner"),
                                )
                            }
                        }

                        uiState.exportDraft.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .testTag("export_error_banner"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        val canSave = summary.totalRecordCount > 0 &&
                            !uiState.exportDraft.isExporting &&
                            (selectedFormat != ExportFormat.ENCRYPTED || isPassphraseValid)
                        Button(
                            onClick = {
                                val fileName = BackupExporter.suggestedFileName(selectedFormat, todayIso)
                                when (selectedFormat) {
                                    ExportFormat.ENCRYPTED -> encryptedLauncher.launch(fileName)
                                    ExportFormat.JSON -> jsonLauncher.launch(fileName)
                                    ExportFormat.CSV -> csvLauncher.launch(fileName)
                                }
                            },
                            enabled = canSave,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("export_save_button"),
                        ) {
                            Text(stringResource(R.string.export_cta))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportBackupScreen(
    uiState: CycleCareUiState = CycleCareUiState(isLoading = false),
    onLoadFileFromUri: (Uri, String) -> Unit = { _, _ -> },
    onUpdatePassphrase: (String) -> Unit = {},
    onSelectRestoreMode: (ImportRestoreMode) -> Unit = {},
    onExecuteImport: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val extended = CycleCareThemeExtras.colors
    val draft = uiState.importDraft

    fun resolveDisplayName(uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment ?: "cyclecare-backup"
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onLoadFileFromUri(uri, resolveDisplayName(uri))
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.import_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    LocalStorageBanner(message = stringResource(R.string.import_validation_notice))
                    Spacer(modifier = Modifier.height(16.dp))

                    CalmSectionCard {
                        Text(
                            text = stringResource(R.string.import_description),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        FilledTonalButton(
                            onClick = {
                                openDocumentLauncher.launch(
                                    arrayOf("application/json", "text/plain", "*/*"),
                                )
                            },
                            enabled = !draft.isImporting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("import_choose_file_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.UploadFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.import_cta))
                        }

                        draft.selectedFileName?.let { name ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.import_selected_file, name),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("import_selected_file_label"),
                            )
                        }

                        if (draft.requiresPassphrase) {
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedTextField(
                                value = draft.passphrase,
                                onValueChange = onUpdatePassphrase,
                                label = { Text(stringResource(R.string.import_passphrase_label)) },
                                supportingText = { Text(stringResource(R.string.import_passphrase_hint)) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Key,
                                        contentDescription = null,
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("import_passphrase_input"),
                            )
                        }

                        if (draft.rawFileContent != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.import_restore_mode_label),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = draft.restoreMode == ImportRestoreMode.REPLACE_ALL,
                                    onClick = { onSelectRestoreMode(ImportRestoreMode.REPLACE_ALL) },
                                    label = { Text(stringResource(R.string.import_mode_replace)) },
                                    modifier = Modifier.testTag("import_mode_replace"),
                                )
                                FilterChip(
                                    selected = draft.restoreMode == ImportRestoreMode.MERGE,
                                    onClick = { onSelectRestoreMode(ImportRestoreMode.MERGE) },
                                    label = { Text(stringResource(R.string.import_mode_merge)) },
                                    modifier = Modifier.testTag("import_mode_merge"),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (draft.restoreMode == ImportRestoreMode.REPLACE_ALL) {
                                    stringResource(R.string.import_mode_replace_note)
                                } else {
                                    stringResource(R.string.import_mode_merge_note)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        draft.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .testTag("import_error_banner"),
                                )
                            }
                        }

                        draft.statusMessage?.let { status ->
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = extended.wellnessContainer,
                            ) {
                                Text(
                                    text = status,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extended.onWellnessContainer,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .testTag("import_status_banner"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        val canRestore = !draft.rawFileContent.isNullOrBlank() &&
                            !draft.isImporting &&
                            (!draft.requiresPassphrase || draft.passphrase.isNotEmpty())
                        Button(
                            onClick = onExecuteImport,
                            enabled = canRestore,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("import_restore_button"),
                        ) {
                            Text(
                                if (draft.isImporting) {
                                    stringResource(R.string.import_restoring)
                                } else {
                                    stringResource(R.string.import_restore_cta)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteAllScreen(
    deleteCompleted: Boolean,
    onConfirmDeleteAll: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var acknowledged by remember { mutableStateOf(false) }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.delete_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    CalmSectionCard(
                        containerColor = CycleCareThemeExtras.colors.periodContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.delete_warning),
                            style = MaterialTheme.typography.bodyLarge,
                            color = CycleCareThemeExtras.colors.onPeriodContainer,
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Surface(
                        onClick = { acknowledged = !acknowledged },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Checkbox(
                                checked = acknowledged,
                                onCheckedChange = { acknowledged = it },
                                modifier = Modifier.testTag("delete_confirm_checkbox"),
                            )
                            Text(
                                text = stringResource(R.string.delete_confirm_checkbox),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (deleteCompleted) {
                        CalmSectionCard(containerColor = CycleCareThemeExtras.colors.wellnessContainer) {
                            Text(
                                text = stringResource(R.string.delete_done),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CycleCareThemeExtras.colors.onWellnessContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Button(
                        onClick = onConfirmDeleteAll,
                        enabled = acknowledged,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("delete_confirm_button"),
                    ) {
                        Text(stringResource(R.string.delete_cta))
                    }
                }
            }
        }
    }
}

@Composable
fun PrivacySafetyScreen(
    onBack: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.privacy_safety_title),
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
                            text = stringResource(R.string.privacy_section_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.privacy_section_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    CalmSectionCard(containerColor = CycleCareThemeExtras.colors.safetyContainer) {
                        Text(
                            text = stringResource(R.string.safety_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = CycleCareThemeExtras.colors.onSafetyContainer,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.safety_section_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CycleCareThemeExtras.colors.onSafetyContainer,
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    CalmSectionCard(modifier = Modifier.testTag("clinical_qa_readiness_card")) {
                        Text(
                            text = stringResource(R.string.qa_readiness_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.qa_readiness_verified_heading),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.qa_readiness_verified_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.qa_readiness_pending_heading),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.qa_readiness_pending_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onOpenPrivacyPolicy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("privacy_safety_open_policy_button"),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.privacy_safety_open_policy))
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    AboutAndContactCard()
                }
            }
        }
    }
}

@Composable
fun AboutAndContactCard(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val extended = CycleCareThemeExtras.colors
    val email = stringResource(R.string.about_contact_email)
    val emailSubject = stringResource(R.string.about_contact_email_subject)
    val copiedFallback = stringResource(R.string.about_contact_copied_fallback, email)

    CalmSectionCard(
        modifier = modifier.testTag("settings_about_card"),
    ) {
        Text(
            text = stringResource(R.string.about_section_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = extended.wellnessContainer.copy(alpha = 0.72f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = extended.wellnessTeal,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = stringResource(R.string.about_free_no_ads_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = extended.onWellnessContainer,
                    )
                    Text(
                        text = stringResource(R.string.about_free_no_ads_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.onWellnessContainer,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(
                    R.string.about_developer_label,
                    stringResource(R.string.about_developer_name),
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("settings_developer_text"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.about_contact_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:$email?subject=${Uri.encode(emailSubject)}")
                }
                val launched = runCatching { context.startActivity(mailIntent) }.isSuccess
                if (!launched) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("CycleCare Contact Email", email))
                    Toast.makeText(context, copiedFallback, Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("settings_contact_email_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(
                imageVector = Icons.Outlined.Email,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = email,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        val publicPolicyUrl = stringResource(R.string.public_privacy_policy_url).trim()
        if (publicPolicyUrl.startsWith("https://")) {
            val policyCopiedFallback = stringResource(
                R.string.about_public_privacy_policy_copied_fallback,
                publicPolicyUrl,
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(publicPolicyUrl))
                    val launched = runCatching { context.startActivity(viewIntent) }.isSuccess
                    if (!launched) {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("CycleCare Privacy Policy URL", publicPolicyUrl))
                        Toast.makeText(context, policyCopiedFallback, Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("settings_public_privacy_policy_button"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.about_public_privacy_policy_cta),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
