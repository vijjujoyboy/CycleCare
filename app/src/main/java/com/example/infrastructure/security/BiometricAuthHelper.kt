package com.example.infrastructure.security

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R

enum class BiometricHardwareStatus {
    READY,
    NOT_ENROLLED,
    DEVICE_CREDENTIAL_ONLY,
    UNAVAILABLE,
}

sealed interface BiometricPromptOutcome {
    data object Succeeded : BiometricPromptOutcome
    data object Cancelled : BiometricPromptOutcome
    data class FailedAttempt(val message: String) : BiometricPromptOutcome
    data class Error(val errorCode: Int, val message: String) : BiometricPromptOutcome
}

object BiometricAuthHelper {

    private const val BIOMETRIC_ANY =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun checkStatus(
        context: Context,
        allowDeviceCredentialFallback: Boolean = false,
    ): BiometricHardwareStatus {
        val manager = BiometricManager.from(context)
        val biometricResult = manager.canAuthenticate(BIOMETRIC_ANY)
        if (biometricResult == BiometricManager.BIOMETRIC_SUCCESS) {
            return BiometricHardwareStatus.READY
        }

        if (allowDeviceCredentialFallback && canAuthenticateDeviceCredential(manager)) {
            return BiometricHardwareStatus.DEVICE_CREDENTIAL_ONLY
        }

        return when (biometricResult) {
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricHardwareStatus.NOT_ENROLLED
            else -> BiometricHardwareStatus.UNAVAILABLE
        }
    }

    private fun canAuthenticateDeviceCredential(manager: BiometricManager): Boolean {
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BIOMETRIC_ANY or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
        return runCatching {
            manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
    }

    fun buildPromptInfo(
        context: Context,
        hasPinFallback: Boolean,
    ): BiometricPrompt.PromptInfo {
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(context.getString(R.string.app_lock_biometric_prompt_title))
            .setSubtitle(context.getString(R.string.app_lock_biometric_prompt_subtitle))
            .setConfirmationRequired(false)

        if (hasPinFallback) {
            builder
                .setNegativeButtonText(context.getString(R.string.app_lock_use_pin))
                .setAllowedAuthenticators(BIOMETRIC_ANY)
        } else {
            val manager = BiometricManager.from(context)
            val credentialAuthenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BIOMETRIC_ANY or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            }
            val supportsCredential = runCatching {
                manager.canAuthenticate(credentialAuthenticators) == BiometricManager.BIOMETRIC_SUCCESS
            }.getOrDefault(false)

            if (supportsCredential) {
                builder.setAllowedAuthenticators(credentialAuthenticators)
            } else {
                builder
                    .setNegativeButtonText(context.getString(R.string.app_lock_biometric_cancel))
                    .setAllowedAuthenticators(BIOMETRIC_ANY)
            }
        }

        return builder.build()
    }

    fun authenticate(
        activity: FragmentActivity,
        hasPinFallback: Boolean,
        onOutcome: (BiometricPromptOutcome) -> Unit,
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onOutcome(BiometricPromptOutcome.Succeeded)
                }

                override fun onAuthenticationFailed() {
                    onOutcome(
                        BiometricPromptOutcome.FailedAttempt(
                            activity.getString(R.string.app_lock_biometric_not_recognized),
                        ),
                    )
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    ) {
                        onOutcome(BiometricPromptOutcome.Cancelled)
                    } else {
                        onOutcome(
                            BiometricPromptOutcome.Error(
                                errorCode = errorCode,
                                message = errString.toString(),
                            ),
                        )
                    }
                }
            },
        )

        val promptInfo = buildPromptInfo(
            context = activity,
            hasPinFallback = hasPinFallback,
        )
        runCatching {
            prompt.authenticate(promptInfo)
        }.onFailure { err ->
            onOutcome(
                BiometricPromptOutcome.Error(
                    errorCode = BiometricPrompt.ERROR_HW_UNAVAILABLE,
                    message = err.localizedMessage
                        ?: activity.getString(R.string.app_lock_biometric_unavailable),
                ),
            )
        }
    }

    fun createEnrollIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val enrollIntent = Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, BIOMETRIC_ANY)
            }
            if (enrollIntent.resolveActivity(context.packageManager) != null) {
                return enrollIntent
            }
        }
        return Intent(Settings.ACTION_SECURITY_SETTINGS)
    }
}
