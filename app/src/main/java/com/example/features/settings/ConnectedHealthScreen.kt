package com.example.features.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.application.CycleCareUiState
import com.example.infrastructure.health.HealthConnectAvailability
import com.example.infrastructure.health.HealthConnectSyncManager
import com.example.infrastructure.health.HealthConnectSyncSummary
import com.example.infrastructure.health.StepSensorAvailability
import com.example.infrastructure.health.StepSensorReader
import com.example.infrastructure.health.StepSensorReading
import com.example.infrastructure.security.PartnerSnapshotOptions
import com.example.infrastructure.security.PartnerSnapshotSharer
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.CycleCareSubScreenTopBar
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ConnectedHealthScreen(
    uiState: CycleCareUiState,
    onSyncFromHealthConnect: suspend (HealthConnectSyncManager) -> HealthConnectSyncSummary,
    onUpdateWalkingStepsFromHardware: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extended = CycleCareThemeExtras.colors

    val hcManager = remember(context) { HealthConnectSyncManager(context) }
    val stepReader = remember(context) { StepSensorReader(context) }

    var hcSummary by remember {
        mutableStateOf(
            HealthConnectSyncSummary(availability = hcManager.checkAvailability()),
        )
    }
    var stepReading by remember {
        mutableStateOf(StepSensorReading(availability = stepReader.checkAvailability()))
    }

    var shareOptions by remember { mutableStateOf(PartnerSnapshotOptions()) }
    var sharePassphrase by remember { mutableStateOf("") }
    var shareFeedback by remember { mutableStateOf<String?>(null) }
    var shareError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val granted = hcManager.getGrantedPermissions()
        hcSummary = hcSummary.copy(
            availability = hcManager.checkAvailability(),
            grantedPermissions = granted,
        )
    }

    val hcPermissionsLauncher = rememberLauncherForActivityResult(
        contract = HealthConnectSyncManager.createPermissionsLauncherContract(),
    ) { granted ->
        hcSummary = hcSummary.copy(
            grantedPermissions = granted,
            statusMessage = "Health Connect permissions updated (${granted.size}/${HealthConnectSyncManager.REQUIRED_PERMISSIONS.size} granted).",
            errorMessage = null,
        )
    }

    val activityRecognitionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scope.launch {
                val reading = withContext(Dispatchers.Default) { stepReader.readTodayStepsFromHardware() }
                stepReading = reading
                reading.stepsToday?.let { onUpdateWalkingStepsFromHardware(it) }
            }
        } else {
            stepReading = StepSensorReading(
                availability = StepSensorAvailability.PermissionRequired,
                message = context.getString(R.string.step_sensor_permission_denied),
            )
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            CycleCareSubScreenTopBar(
                title = stringResource(R.string.connected_health_title),
                onBack = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                ResponsiveScreenContainer {
                    // Honest Cloud Sync Status Notice
                    CalmSectionCard(
                        containerColor = extended.lavenderCard,
                        modifier = Modifier.testTag("connected_cloud_notice_card"),
                    ) {
                        StatusPillBadge(
                            text = stringResource(R.string.cloud_sync_off_badge),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary,
                            icon = Icons.Outlined.CloudOff,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.cloud_sync_off_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.cloud_sync_off_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.onLavenderCard,
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeader(title = stringResource(R.string.health_connect_section_title))
                    Spacer(modifier = Modifier.height(10.dp))

                    CalmSectionCard(modifier = Modifier.testTag("health_connect_card")) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.HealthAndSafety, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (hcSummary.availability) {
                                        HealthConnectAvailability.Available ->
                                            stringResource(R.string.hc_status_available, hcSummary.grantedPermissions.size, hcSummary.requiredPermissionsCount)
                                        HealthConnectAvailability.UpdateRequired ->
                                            stringResource(R.string.hc_status_update_required)
                                        HealthConnectAvailability.NotInstalled ->
                                            stringResource(R.string.hc_status_not_installed)
                                        HealthConnectAvailability.UnsupportedOs ->
                                            stringResource(R.string.hc_status_unsupported)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.hc_scopes_summary),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = {
                                hcPermissionsLauncher.launch(HealthConnectSyncManager.REQUIRED_PERMISSIONS)
                            },
                            enabled = hcSummary.availability == HealthConnectAvailability.Available,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("hc_grant_permissions_button"),
                        ) {
                            Text(stringResource(R.string.hc_grant_permissions_cta))
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    hcSummary = hcSummary.copy(isSyncing = true, errorMessage = null)
                                    scope.launch {
                                        hcSummary = withContext(Dispatchers.IO) {
                                            onSyncFromHealthConnect(hcManager)
                                        }
                                    }
                                },
                                enabled = hcSummary.availability == HealthConnectAvailability.Available && !hcSummary.isSyncing,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("hc_sync_now_button"),
                            ) {
                                Text(stringResource(R.string.hc_sync_now_cta))
                            }
                            OutlinedButton(
                                onClick = {
                                    hcSummary = hcSummary.copy(isSyncing = true, errorMessage = null)
                                    scope.launch {
                                        hcSummary = withContext(Dispatchers.IO) {
                                            hcManager.exportPeriodsToHealthConnect(uiState.periods)
                                        }
                                    }
                                },
                                enabled = hcSummary.availability == HealthConnectAvailability.Available && !hcSummary.isSyncing,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("hc_export_periods_button"),
                            ) {
                                Text(stringResource(R.string.hc_export_periods_cta))
                            }
                        }

                        hcSummary.statusMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        hcSummary.errorMessage?.let { err ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeader(title = stringResource(R.string.step_sensor_section_title))
                    Spacer(modifier = Modifier.height(10.dp))

                    CalmSectionCard(modifier = Modifier.testTag("step_sensor_card")) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.DirectionsWalk, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.step_sensor_current_steps, uiState.todayHabitLog.walkingSteps),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = when (stepReading.availability) {
                                        StepSensorAvailability.Available -> stringResource(R.string.step_sensor_available)
                                        StepSensorAvailability.PermissionRequired -> stringResource(R.string.step_sensor_permission_needed)
                                        StepSensorAvailability.SensorUnavailable -> stringResource(R.string.step_sensor_unavailable)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        stepReading.message?.let { msg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = {
                                when (stepReader.checkAvailability()) {
                                    StepSensorAvailability.PermissionRequired -> {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                            activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                                        }
                                    }
                                    StepSensorAvailability.Available -> {
                                        scope.launch {
                                            val reading = withContext(Dispatchers.Default) { stepReader.readTodayStepsFromHardware() }
                                            stepReading = reading
                                            reading.stepsToday?.let { onUpdateWalkingStepsFromHardware(it) }
                                        }
                                    }
                                    StepSensorAvailability.SensorUnavailable -> {
                                        stepReading = StepSensorReading(
                                            availability = StepSensorAvailability.SensorUnavailable,
                                            message = context.getString(R.string.step_sensor_unavailable),
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("step_sensor_read_button"),
                        ) {
                            Text(stringResource(R.string.step_sensor_read_cta))
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeader(title = stringResource(R.string.partner_share_section_title))
                    Spacer(modifier = Modifier.height(10.dp))

                    CalmSectionCard(modifier = Modifier.testTag("partner_snapshot_card")) {
                        Text(
                            text = stringResource(R.string.partner_share_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SnapshotCheckboxRow(
                            checked = shareOptions.includeCycleSummary,
                            label = stringResource(R.string.partner_share_opt_cycle),
                            tag = "partner_opt_cycle",
                            onCheckedChange = { shareOptions = shareOptions.copy(includeCycleSummary = it) },
                        )
                        SnapshotCheckboxRow(
                            checked = shareOptions.includeSymptomsSummary,
                            label = stringResource(R.string.partner_share_opt_symptoms),
                            tag = "partner_opt_symptoms",
                            onCheckedChange = { shareOptions = shareOptions.copy(includeSymptomsSummary = it) },
                        )
                        SnapshotCheckboxRow(
                            checked = shareOptions.includeFertilityObservations,
                            label = stringResource(R.string.partner_share_opt_fertility),
                            tag = "partner_opt_fertility",
                            onCheckedChange = { shareOptions = shareOptions.copy(includeFertilityObservations = it) },
                        )
                        SnapshotCheckboxRow(
                            checked = shareOptions.includePregnancyMilestones,
                            label = stringResource(R.string.partner_share_opt_pregnancy),
                            tag = "partner_opt_pregnancy",
                            onCheckedChange = { shareOptions = shareOptions.copy(includePregnancyMilestones = it) },
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = sharePassphrase,
                            onValueChange = {
                                sharePassphrase = it
                                shareError = null
                            },
                            label = { Text(stringResource(R.string.export_passphrase_label)) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("partner_share_passphrase_input"),
                        )

                        shareError?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        shareFeedback?.let { msg ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                when {
                                    !shareOptions.hasAnySelected ->
                                        shareError = context.getString(R.string.partner_share_select_error)
                                    sharePassphrase.length < 6 ->
                                        shareError = context.getString(R.string.partner_share_passphrase_error)
                                    else -> {
                                        runCatching {
                                            val chooser = PartnerSnapshotSharer.createEncryptedSnapshotShareIntent(
                                                context = context,
                                                uiState = uiState,
                                                options = shareOptions,
                                                passphrase = sharePassphrase,
                                            )
                                            context.startActivity(chooser)
                                        }.onSuccess {
                                            shareError = null
                                            shareFeedback = context.getString(R.string.partner_share_ready)
                                        }.onFailure { err ->
                                            shareError = err.localizedMessage ?: "Unable to prepare encrypted snapshot."
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("partner_share_button"),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.partner_share_cta))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotCheckboxRow(
    checked: Boolean,
    label: String,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}
