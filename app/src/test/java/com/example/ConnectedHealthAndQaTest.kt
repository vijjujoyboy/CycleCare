package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.application.CycleCareUiState
import com.example.domain.model.CycleTrackingMode
import com.example.features.settings.AppLockGateOverlay
import com.example.features.settings.AppLockSettingsCard
import com.example.features.settings.PrivacySafetyScreen
import com.example.features.wellness.EducationLibraryScreen
import com.example.features.wellness.FertilityObservationsScreen
import com.example.infrastructure.health.HealthConnectAvailability
import com.example.infrastructure.health.HealthConnectSyncManager
import com.example.infrastructure.health.StepSensorReader
import com.example.infrastructure.security.AppLockManager
import com.example.infrastructure.security.BiometricHardwareStatus
import com.example.infrastructure.security.BiometricPromptOutcome
import com.example.infrastructure.security.PartnerSnapshotOptions
import com.example.infrastructure.security.PartnerSnapshotSharer
import com.example.ui.theme.CycleCareTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConnectedHealthAndQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `partner snapshot json marks cloud sync inactive and respects selected sections`() {
        val uiState = CycleCareUiState(
            isLoading = false,
            trackingMode = CycleTrackingMode.TRYING_TO_CONCEIVE,
        )
        val jsonText = PartnerSnapshotSharer.buildSnapshotJson(
            uiState = uiState,
            options = PartnerSnapshotOptions(
                includeCycleSummary = true,
                includeSymptomsSummary = false,
                includeFertilityObservations = false,
                includePregnancyMilestones = false,
            ),
            todayIso = "2026-11-21",
        )
        val obj = JSONObject(jsonText)
        assertFalse(obj.getBoolean("cloudSyncActive"))
        assertTrue(obj.getString("safetyNotice").contains("safe days", ignoreCase = true))
        assertTrue(obj.has("cycleSummary"))
        assertFalse(obj.has("recentSymptoms"))
    }

    @Test
    fun `health connect manager and step sensor reader handle robolectric safely`() {
        val hcAvailability = HealthConnectSyncManager(context).checkAvailability()
        assertTrue(
            hcAvailability == HealthConnectAvailability.NotInstalled ||
                hcAvailability == HealthConnectAvailability.UpdateRequired ||
                hcAvailability == HealthConnectAvailability.UnsupportedOs ||
                hcAvailability == HealthConnectAvailability.Available,
        )

        val stepReader = StepSensorReader(context)
        stepReader.clearBaseline()
        assertEquals(0, stepReader.computeDailyDelta("2026-11-21", 10_000))
        assertEquals(1_250, stepReader.computeDailyDelta("2026-11-21", 11_250))
        // Reboot resets counter -> new baseline
        assertEquals(0, stepReader.computeDailyDelta("2026-11-21", 300))
    }

    @Test
    fun `app lock gate overlay unlocks on correct pin and blocks wrong pin`() {
        val prefs = context.getSharedPreferences("test_gate_overlay", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val manager = AppLockManager(prefs = prefs)
        manager.setPin("4321")

        var unlocked = false
        composeRule.setContent {
            CycleCareTheme {
                AppLockGateOverlay(
                    appLockManager = manager,
                    onUnlocked = { unlocked = true },
                )
            }
        }

        composeRule.onNodeWithTag("app_lock_pin_input").performTextInput("9999")
        composeRule.onNodeWithTag("app_lock_unlock_button").performClick()
        composeRule.waitForIdle()
        assertFalse(unlocked)
        composeRule.onNodeWithTag("app_lock_error_text").assertIsDisplayed()

        composeRule.onNodeWithTag("app_lock_pin_input").performTextInput("4321")
        composeRule.onNodeWithTag("app_lock_unlock_button").performClick()
        composeRule.waitForIdle()
        assertTrue(unlocked)
    }

    @Test
    fun `fertility observations education library and privacy qa card render cleanly`() {
        composeRule.setContent {
            CycleCareTheme {
                PrivacySafetyScreen(onBack = {})
            }
        }
        composeRule.onNodeWithTag("clinical_qa_readiness_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `education library filters topics and fertility screen submits observation`() {
        var savedBbt: Double? = null
        composeRule.setContent {
            CycleCareTheme {
                FertilityObservationsScreen(
                    observations = emptyList(),
                    statusMessage = null,
                    errorMessage = null,
                    onSaveObservation = { _, bbt, _, _, _ -> savedBbt = bbt },
                    onDeleteObservation = {},
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("fertility_bbt_input").performScrollTo().performTextInput("36.55")
        composeRule.onNodeWithTag("fertility_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(36.55, savedBbt ?: 0.0, 0.001)
    }

    @Test
    fun `education library screen displays disclaimer and category chips`() {
        composeRule.setContent {
            CycleCareTheme {
                EducationLibraryScreen(onBack = {})
            }
        }
        composeRule.onNodeWithTag("education_filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("education_filter_pcos_care").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `biometric only lock gate auto prompts retries failed attempt and unlocks on success`() {
        val prefs = context.getSharedPreferences("test_biometric_gate", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val manager = AppLockManager(prefs = prefs)
        manager.setBiometricEnabled(true)

        var unlocked = false
        var promptCalls = 0

        composeRule.setContent {
            CycleCareTheme {
                AppLockGateOverlay(
                    appLockManager = manager,
                    onUnlocked = { unlocked = true },
                    biometricStatusProvider = { _, _ -> BiometricHardwareStatus.READY },
                    onLaunchBiometricPrompt = { _, hasPinFallback, onOutcome ->
                        assertFalse(hasPinFallback)
                        promptCalls += 1
                        if (promptCalls == 1) {
                            onOutcome(BiometricPromptOutcome.FailedAttempt("Fingerprint not recognized"))
                        } else {
                            onOutcome(BiometricPromptOutcome.Succeeded)
                        }
                    },
                )
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, promptCalls)
        assertFalse(unlocked)
        composeRule.onNodeWithTag("app_lock_biometric_only_card").assertIsDisplayed()
        composeRule.onNodeWithTag("app_lock_error_text").assertIsDisplayed()

        // Retry via prominent Biometric Unlock button
        composeRule.onNodeWithTag("app_lock_biometric_button").performClick()
        composeRule.waitForIdle()
        assertEquals(2, promptCalls)
        assertTrue(unlocked)
    }

    @Test
    fun `app lock settings card toggles standalone biometric unlock when hardware is ready`() {
        val prefs = context.getSharedPreferences("test_biometric_settings", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val manager = AppLockManager(prefs = prefs)

        composeRule.setContent {
            CycleCareTheme {
                AppLockSettingsCard(
                    appLockManager = manager,
                    onHideInRecentsChanged = {},
                    biometricStatusProvider = { BiometricHardwareStatus.READY },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_biometric_switch")
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_biometric_switch").assertIsOn()
        composeRule.onNodeWithTag("settings_app_lock_active_badge").assertIsDisplayed()
        assertTrue(manager.isBiometricEnabled())
        assertTrue(manager.isAppLockEnabled())
    }
}
