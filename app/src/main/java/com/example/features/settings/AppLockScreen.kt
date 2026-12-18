package com.example.features.settings

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.infrastructure.security.AppLockManager
import com.example.infrastructure.security.AppLockTimeout
import com.example.infrastructure.security.BiometricAuthHelper
import com.example.infrastructure.security.BiometricHardwareStatus
import com.example.infrastructure.security.BiometricPromptOutcome
import com.example.infrastructure.security.PinVerifyResult
import com.example.ui.components.CalmSectionCard
import com.example.ui.components.ResponsiveScreenContainer
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.CycleCareThemeExtras

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

@Composable
fun AppLockGateOverlay(
    appLockManager: AppLockManager,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    biometricStatusProvider: (Context, Boolean) -> BiometricHardwareStatus = { ctx, allowDeviceCred ->
        BiometricAuthHelper.checkStatus(ctx, allowDeviceCredentialFallback = allowDeviceCred)
    },
    onLaunchBiometricPrompt: ((FragmentActivity?, Boolean, (BiometricPromptOutcome) -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val snapshot = remember { appLockManager.snapshot() }
    var pinInput by remember { mutableStateOf("") }
    var lockoutSeconds by remember { mutableStateOf(snapshot.lockoutRemainingSeconds) }
    var errorMessage by remember {
        mutableStateOf(
            if (snapshot.lockoutRemainingSeconds > 0) {
                context.getString(R.string.app_lock_locked_out, snapshot.lockoutRemainingSeconds)
            } else {
                null
            },
        )
    }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            errorMessage = context.getString(R.string.app_lock_locked_out, lockoutSeconds)
            delay(1_000L)
            val next = lockoutSeconds - 1
            lockoutSeconds = next
            if (next <= 0) {
                errorMessage = null
            }
        }
    }

    val biometricStatus = remember(context, snapshot.biometricEnabled, snapshot.isPinConfigured) {
        if (!snapshot.biometricEnabled) {
            BiometricHardwareStatus.UNAVAILABLE
        } else {
            biometricStatusProvider(context, !snapshot.isPinConfigured)
        }
    }

    val canUseBiometric = remember(
        snapshot.biometricEnabled,
        snapshot.isPinConfigured,
        biometricStatus,
        activity,
        onLaunchBiometricPrompt,
    ) {
        snapshot.biometricEnabled &&
            (activity != null || onLaunchBiometricPrompt != null) &&
            (
                biometricStatus == BiometricHardwareStatus.READY ||
                    (!snapshot.isPinConfigured && biometricStatus == BiometricHardwareStatus.DEVICE_CREDENTIAL_ONLY)
                )
    }

    val handleBiometricOutcome: (BiometricPromptOutcome) -> Unit = { outcome ->
        when (outcome) {
            BiometricPromptOutcome.Succeeded -> {
                errorMessage = null
                appLockManager.markBiometricVerified()
                onUnlocked()
            }
            BiometricPromptOutcome.Cancelled -> Unit
            is BiometricPromptOutcome.FailedAttempt -> {
                errorMessage = outcome.message
            }
            is BiometricPromptOutcome.Error -> {
                errorMessage = outcome.message
            }
        }
    }

    val launchBiometricPrompt: () -> Unit = remember(
        activity,
        snapshot.isPinConfigured,
        onLaunchBiometricPrompt,
    ) {
        {
            errorMessage = null
            if (onLaunchBiometricPrompt != null) {
                onLaunchBiometricPrompt(activity, snapshot.isPinConfigured, handleBiometricOutcome)
            } else if (activity != null) {
                BiometricAuthHelper.authenticate(
                    activity = activity,
                    hasPinFallback = snapshot.isPinConfigured,
                    onOutcome = handleBiometricOutcome,
                )
            }
        }
    }

    LaunchedEffect(canUseBiometric) {
        if (canUseBiometric) {
            launchBiometricPrompt()
        }
    }

    BackHandler(enabled = true) {
        activity?.moveTaskToBack(true)
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            }
            .testTag("app_lock_gate_overlay"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            ResponsiveScreenContainer {
                CalmSectionCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = if (snapshot.biometricEnabled && !snapshot.isPinConfigured) {
                                CircleShape
                            } else {
                                MaterialTheme.shapes.medium
                            },
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Icon(
                                imageVector = if (snapshot.biometricEnabled && !snapshot.isPinConfigured) {
                                    Icons.Outlined.Fingerprint
                                } else {
                                    Icons.Outlined.Lock
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(12.dp).size(28.dp),
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_lock_gate_title),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = if (snapshot.isPinConfigured) {
                                    stringResource(R.string.app_lock_gate_subtitle)
                                } else {
                                    stringResource(R.string.app_lock_biometric_only_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (snapshot.isPinConfigured) {
                        Spacer(modifier = Modifier.height(18.dp))

                        val submitPin = {
                            if (pinInput.length >= 4 && lockoutSeconds <= 0) {
                                when (val result = appLockManager.verifyPin(pinInput)) {
                                    PinVerifyResult.Verified,
                                    PinVerifyResult.NotConfigured,
                                    -> {
                                        pinInput = ""
                                        lockoutSeconds = 0
                                        onUnlocked()
                                    }
                                    is PinVerifyResult.Invalid -> {
                                        pinInput = ""
                                        errorMessage = context.getString(
                                            R.string.app_lock_wrong_pin,
                                            result.attemptsRemaining,
                                        )
                                    }
                                    is PinVerifyResult.LockedOut -> {
                                        pinInput = ""
                                        lockoutSeconds = result.remainingSeconds
                                        errorMessage = context.getString(
                                            R.string.app_lock_locked_out,
                                            result.remainingSeconds,
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { raw ->
                                pinInput = raw.filter { it in '0'..'9' }.take(8)
                                if (lockoutSeconds <= 0) {
                                    errorMessage = null
                                }
                            },
                            label = { Text(stringResource(R.string.app_lock_pin_label)) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitPin() }),
                            enabled = lockoutSeconds <= 0,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_lock_pin_input"),
                        )

                        errorMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("app_lock_error_text"),
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = submitPin,
                            enabled = pinInput.length >= 4 && lockoutSeconds <= 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("app_lock_unlock_button"),
                        ) {
                            Text(stringResource(R.string.app_lock_unlock_cta))
                        }

                        if (canUseBiometric) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FilledTonalButton(
                                onClick = launchBiometricPrompt,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("app_lock_biometric_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Fingerprint,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.app_lock_biometric_cta))
                            }
                        }
                    } else {
                        // Biometric-only mode (no custom app PIN configured)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                                .testTag("app_lock_biometric_only_card"),
                        ) {
                            errorMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .padding(bottom = 12.dp)
                                        .testTag("app_lock_error_text"),
                                )
                            }

                            if (canUseBiometric) {
                                Button(
                                    onClick = launchBiometricPrompt,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("app_lock_biometric_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Fingerprint,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.app_lock_biometric_cta))
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.app_lock_biometric_recovery_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )
                                OutlinedButton(
                                    onClick = {
                                        appLockManager.setBiometricEnabled(false)
                                        onUnlocked()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("app_lock_biometric_recovery_button"),
                                ) {
                                    Text(stringResource(R.string.app_lock_biometric_recovery_cta))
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
fun AppLockSettingsCard(
    appLockManager: AppLockManager,
    onHideInRecentsChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onLockAppNow: (() -> Unit)? = null,
    biometricStatusProvider: (Context) -> BiometricHardwareStatus = { ctx ->
        BiometricAuthHelper.checkStatus(ctx, allowDeviceCredentialFallback = false)
    },
) {
    val context = LocalContext.current
    val extended = CycleCareThemeExtras.colors
    var snapshot by remember { mutableStateOf(appLockManager.snapshot()) }
    var showPinEditor by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    var biometricStatus by remember(context) {
        mutableStateOf(biometricStatusProvider(context))
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                biometricStatus = biometricStatusProvider(context)
                snapshot = appLockManager.snapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val biometricHardwareReady = biometricStatus == BiometricHardwareStatus.READY
    val isAnyLockActive = snapshot.isAppLockEnabled
    val hasAnyMethod = snapshot.isPinConfigured || snapshot.biometricEnabled

    CalmSectionCard(modifier = modifier.testTag("security_app_lock_card")) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusPillBadge(
                text = stringResource(R.string.security_db_encrypted_badge),
                containerColor = extended.wellnessContainer,
                contentColor = extended.onWellnessContainer,
                icon = Icons.Outlined.EnhancedEncryption,
            )
            if (isAnyLockActive) {
                StatusPillBadge(
                    text = stringResource(R.string.app_lock_biometric_active_badge),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = Icons.Outlined.VerifiedUser,
                    modifier = Modifier.testTag("settings_app_lock_active_badge"),
                )
            } else if (hasAnyMethod) {
                StatusPillBadge(
                    text = stringResource(R.string.app_lock_paused_badge),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = Icons.Outlined.Lock,
                    modifier = Modifier.testTag("settings_app_lock_paused_badge"),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.security_section_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.security_db_encryption_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Master App Lock On/Off Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = stringResource(R.string.app_lock_master_toggle_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = if (isAnyLockActive) {
                            stringResource(R.string.app_lock_master_toggle_sub_on)
                        } else {
                            stringResource(R.string.app_lock_master_toggle_sub_off)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = isAnyLockActive,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        if (hasAnyMethod) {
                            appLockManager.setAppLockEnabled(true)
                            feedback = null
                        } else if (biometricHardwareReady) {
                            appLockManager.setBiometricEnabled(true)
                            feedback = null
                        } else {
                            showPinEditor = true
                            feedback = context.getString(R.string.app_lock_setup_required_hint)
                        }
                    } else {
                        appLockManager.setAppLockEnabled(false)
                        showPinEditor = false
                        feedback = null
                    }
                    snapshot = appLockManager.snapshot()
                },
                modifier = Modifier.testTag("settings_app_lock_master_switch"),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = {
                    showPinEditor = !showPinEditor
                    feedback = null
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("settings_toggle_pin_editor_button"),
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (snapshot.isPinConfigured) {
                        stringResource(R.string.app_lock_change_pin)
                    } else {
                        stringResource(R.string.app_lock_enable_pin)
                    },
                )
            }
            if (snapshot.isPinConfigured) {
                OutlinedButton(
                    onClick = {
                        appLockManager.disablePin()
                        snapshot = appLockManager.snapshot()
                        showPinEditor = false
                        newPin = ""
                        confirmPin = ""
                        feedback = context.getString(R.string.app_lock_pin_removed)
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("settings_disable_pin_button"),
                ) {
                    Text(stringResource(R.string.app_lock_disable_pin))
                }
            }
        }

        if (showPinEditor) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter { ch -> ch in '0'..'9' }.take(8) },
                        label = { Text(stringResource(R.string.app_lock_new_pin_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_new_pin_input"),
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { confirmPin = it.filter { ch -> ch in '0'..'9' }.take(8) },
                        label = { Text(stringResource(R.string.app_lock_confirm_pin_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_confirm_pin_input"),
                    )
                    Button(
                        onClick = {
                            when {
                                !AppLockManager.isValidPinFormat(newPin) ->
                                    feedback = context.getString(R.string.app_lock_pin_format_error)
                                newPin != confirmPin ->
                                    feedback = context.getString(R.string.app_lock_pin_mismatch)
                                else -> {
                                    appLockManager.setPin(newPin)
                                    snapshot = appLockManager.snapshot()
                                    showPinEditor = false
                                    newPin = ""
                                    confirmPin = ""
                                    feedback = context.getString(R.string.app_lock_pin_saved)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_save_pin_button"),
                    ) {
                        Text(stringResource(R.string.app_lock_save_pin))
                    }
                }
            }
        }

        feedback?.let { msg ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("settings_pin_feedback"),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = stringResource(R.string.app_lock_biometric_toggle_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = when (biometricStatus) {
                            BiometricHardwareStatus.READY -> {
                                if (snapshot.isPinConfigured) {
                                    stringResource(R.string.app_lock_biometric_toggle_sub)
                                } else {
                                    stringResource(R.string.app_lock_biometric_hardware_ready_sub)
                                }
                            }
                            BiometricHardwareStatus.NOT_ENROLLED ->
                                stringResource(R.string.app_lock_biometric_not_enrolled)
                            else ->
                                stringResource(R.string.app_lock_biometric_unavailable)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = snapshot.biometricEnabled,
                enabled = biometricHardwareReady || snapshot.biometricEnabled,
                onCheckedChange = { enabled ->
                    appLockManager.setBiometricEnabled(enabled)
                    snapshot = appLockManager.snapshot()
                },
                modifier = Modifier.testTag("settings_biometric_switch"),
            )
        }

        if (biometricStatus == BiometricHardwareStatus.NOT_ENROLLED) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(BiometricAuthHelper.createEnrollIntent(context))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_biometric_enroll_button"),
            ) {
                Text(stringResource(R.string.app_lock_biometric_enroll_cta))
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(12.dp))

        // Background Lock Delay Selector
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_lock_timeout_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val timeoutLabel = when (snapshot.lockTimeout) {
                        AppLockTimeout.IMMEDIATE -> stringResource(R.string.app_lock_timeout_immediate)
                        AppLockTimeout.AFTER_30_SECONDS -> stringResource(R.string.app_lock_timeout_30s)
                        AppLockTimeout.AFTER_1_MINUTE -> stringResource(R.string.app_lock_timeout_1m)
                        AppLockTimeout.AFTER_5_MINUTES -> stringResource(R.string.app_lock_timeout_5m)
                    }
                    Text(
                        text = if (snapshot.lockTimeout == AppLockTimeout.IMMEDIATE) {
                            stringResource(R.string.app_lock_timeout_sub_immediate)
                        } else {
                            stringResource(R.string.app_lock_timeout_sub_delay, timeoutLabel)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AppLockTimeout.entries.forEach { timeoutOption ->
                    val labelRes = when (timeoutOption) {
                        AppLockTimeout.IMMEDIATE -> R.string.app_lock_timeout_immediate
                        AppLockTimeout.AFTER_30_SECONDS -> R.string.app_lock_timeout_30s
                        AppLockTimeout.AFTER_1_MINUTE -> R.string.app_lock_timeout_1m
                        AppLockTimeout.AFTER_5_MINUTES -> R.string.app_lock_timeout_5m
                    }
                    val tag = "app_lock_timeout_${timeoutOption.storageKey}"
                    FilterChip(
                        selected = snapshot.lockTimeout == timeoutOption,
                        onClick = {
                            appLockManager.setLockTimeout(timeoutOption)
                            snapshot = appLockManager.snapshot()
                        },
                        label = { Text(stringResource(labelRes)) },
                        modifier = Modifier.testTag(tag),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Outlined.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = stringResource(R.string.app_lock_hide_recents_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(R.string.app_lock_hide_recents_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = snapshot.hideInRecents,
                onCheckedChange = { enabled ->
                    appLockManager.setHideInRecents(enabled)
                    snapshot = appLockManager.snapshot()
                    onHideInRecentsChanged(enabled)
                },
                modifier = Modifier.testTag("settings_hide_recents_switch"),
            )
        }

        if (isAnyLockActive && onLockAppNow != null) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onLockAppNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_lock_now_button"),
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.app_lock_lock_now_cta))
            }
        }
    }
}
