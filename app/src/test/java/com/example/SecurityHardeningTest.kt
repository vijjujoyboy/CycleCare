package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.BackupExporter
import com.example.domain.BackupImportResult
import com.example.domain.BackupImporter
import com.example.domain.ExportFormat
import com.example.domain.model.CycleRegularity
import com.example.infrastructure.security.AesKeyWrapper
import com.example.infrastructure.security.AppLockManager
import com.example.infrastructure.security.AppLockTimeout
import com.example.infrastructure.security.BiometricAuthHelper
import com.example.infrastructure.security.BiometricHardwareStatus
import com.example.infrastructure.security.DatabaseKeyManager
import com.example.infrastructure.security.PinVerifyResult
import com.example.infrastructure.security.WrappedSecret
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityHardeningTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `database key manager generates persists and clears wrapped hex passphrase`() {
        val prefs = context.getSharedPreferences("test_db_keys", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        var deleted = false
        val inMemoryWrapper = object : AesKeyWrapper {
            override fun wrap(plaintext: ByteArray): WrappedSecret =
                WrappedSecret(iv = byteArrayOf(1, 2, 3, 4), ciphertext = plaintext.reversedArray())

            override fun unwrap(wrapped: WrappedSecret): ByteArray =
                wrapped.ciphertext.reversedArray()

            override fun deleteKey() {
                deleted = true
            }
        }

        val manager = DatabaseKeyManager(prefs = prefs, wrapper = inMemoryWrapper)
        val firstHex = manager.getOrCreateHexPassphrase()
        assertEquals(64, firstHex.length)
        assertTrue(firstHex.all { it in '0'..'9' || it in 'a'..'f' })

        val secondHex = manager.getOrCreateHexPassphrase()
        assertEquals(firstHex, secondHex)

        manager.clearKeys()
        assertTrue(deleted)
        val regenerated = manager.getOrCreateHexPassphrase()
        assertEquals(64, regenerated.length)
        assertNotEquals(firstHex, regenerated)
    }

    @Test
    fun `app lock manager hashes pin enforces 5 attempt lockout and clears cleanly`() {
        val prefs = context.getSharedPreferences("test_app_lock", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        var nowMs = 1_000_000L
        val manager = AppLockManager(prefs = prefs, clockMillis = { nowMs })

        assertFalse(manager.isAppLockEnabled())
        assertFalse(manager.setPin("12"))
        assertTrue(manager.setPin("2580"))
        assertTrue(manager.isAppLockEnabled())

        assertTrue(manager.verifyPin("2580") is PinVerifyResult.Verified)

        // Biometric toggle requires configured PIN
        manager.setBiometricEnabled(true)
        assertTrue(manager.isBiometricEnabled())
        manager.setHideInRecents(true)
        assertTrue(manager.isHideInRecentsEnabled())

        // 4 failed attempts give remaining attempt counts, 5th triggers 30s lockout
        for (expectedRemaining in listOf(4, 3, 2, 1)) {
            val res = manager.verifyPin("0000")
            assertTrue(res is PinVerifyResult.Invalid)
            assertEquals(expectedRemaining, (res as PinVerifyResult.Invalid).attemptsRemaining)
        }
        val fifth = manager.verifyPin("0000")
        assertTrue(fifth is PinVerifyResult.LockedOut)
        assertEquals(30, (fifth as PinVerifyResult.LockedOut).remainingSeconds)

        // Even correct PIN is blocked during cooldown
        assertTrue(manager.verifyPin("2580") is PinVerifyResult.LockedOut)

        // Advance clock past 30s cooldown
        nowMs += 31_000L
        assertTrue(manager.verifyPin("2580") is PinVerifyResult.Verified)

        manager.clearAll()
        assertFalse(manager.isAppLockEnabled())
        assertFalse(manager.isBiometricEnabled())
        assertFalse(manager.isHideInRecentsEnabled())
    }

    @Test
    fun `backup exporter schema version stays 1 and encrypted envelope decrypts`() {
        val payload = BackupExporter.buildPayload(
            format = ExportFormat.ENCRYPTED,
            periods = emptyList(),
            dayLogs = emptyList(),
            symptoms = emptyList(),
            painLogs = emptyList(),
            remedySessions = emptyList(),
            preferredLanguageCode = "en",
            typicalCycleLengthDays = 28,
            typicalPeriodDurationDays = 5,
            regularity = CycleRegularity.REGULAR,
            exportedDateIso = "2026-11-21",
            passphrase = "strong-test-passphrase",
        )
        val parsed = BackupImporter.parseAndValidate(
            rawContent = payload,
            passphrase = "strong-test-passphrase",
        )
        assertTrue(parsed is BackupImportResult.Success)
        assertEquals(1, (parsed as BackupImportResult.Success).bundle.schemaVersion)
    }

    @Test
    fun `standalone biometric lock protects app without requiring custom pin`() {
        val prefs = context.getSharedPreferences("test_biometric_only_lock", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val manager = AppLockManager(prefs = prefs)

        assertFalse(manager.isAppLockEnabled())
        assertFalse(manager.isBiometricEnabled())

        manager.setBiometricEnabled(true)
        assertTrue(manager.isBiometricEnabled())
        assertTrue(manager.isAppLockEnabled())
        assertFalse(manager.isPinConfigured())

        // Enabling and then removing a PIN keeps standalone biometric lock active
        assertTrue(manager.setPin("5678"))
        manager.disablePin()
        assertFalse(manager.isPinConfigured())
        assertTrue(manager.isBiometricEnabled())
        assertTrue(manager.isAppLockEnabled())

        manager.clearAll()
        assertFalse(manager.isAppLockEnabled())
        assertFalse(manager.isBiometricEnabled())
    }

    @Test
    fun `biometric auth helper builds prompt info and checks hardware status safely`() {
        val status = BiometricAuthHelper.checkStatus(context, allowDeviceCredentialFallback = false)
        assertTrue(
            status == BiometricHardwareStatus.READY ||
                status == BiometricHardwareStatus.NOT_ENROLLED ||
                status == BiometricHardwareStatus.UNAVAILABLE,
        )

        val pinFallbackInfo = BiometricAuthHelper.buildPromptInfo(context, hasPinFallback = true)
        assertEquals(context.getString(R.string.app_lock_biometric_prompt_title), pinFallbackInfo.title.toString())
        assertEquals(context.getString(R.string.app_lock_use_pin), pinFallbackInfo.negativeButtonText.toString())

        val standaloneInfo = BiometricAuthHelper.buildPromptInfo(context, hasPinFallback = false)
        assertEquals(context.getString(R.string.app_lock_biometric_prompt_title), standaloneInfo.title.toString())
    }

    @Test
    fun `master app lock toggle and background lock timeout enforce configured behavior`() {
        val prefs = context.getSharedPreferences("test_app_lock_timeout", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        var elapsedMs = 10_000L
        val manager = AppLockManager(prefs = prefs, elapsedClockMillis = { elapsedMs })

        assertTrue(manager.setPin("2468"))
        assertTrue(manager.isAppLockEnabled())
        assertEquals(AppLockTimeout.IMMEDIATE, manager.getLockTimeout())

        // Immediate locks right after any background trip
        assertTrue(
            manager.shouldLockOnForeground(
                wasBackgrounded = true,
                backgroundedAtElapsedMs = 10_000L,
                nowElapsedMs = 10_500L,
            ),
        )

        // 30-second delay skips lock before 30s and locks at/after 30s
        manager.setLockTimeout(AppLockTimeout.AFTER_30_SECONDS)
        assertEquals(AppLockTimeout.AFTER_30_SECONDS, manager.getLockTimeout())
        assertFalse(
            manager.shouldLockOnForeground(
                wasBackgrounded = true,
                backgroundedAtElapsedMs = 10_000L,
                nowElapsedMs = 39_999L,
            ),
        )
        assertTrue(
            manager.shouldLockOnForeground(
                wasBackgrounded = true,
                backgroundedAtElapsedMs = 10_000L,
                nowElapsedMs = 40_000L,
            ),
        )

        // Master toggle pauses lock without erasing PIN, and resumes cleanly
        manager.setAppLockEnabled(false)
        assertFalse(manager.isAppLockEnabled())
        assertTrue(manager.isPinConfigured())
        assertFalse(
            manager.shouldLockOnForeground(
                wasBackgrounded = true,
                backgroundedAtElapsedMs = 10_000L,
                nowElapsedMs = 999_999L,
            ),
        )

        manager.setAppLockEnabled(true)
        assertTrue(manager.isAppLockEnabled())
    }
}
