package com.example.infrastructure.security

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class AppLockTimeout(
    val storageKey: String,
    val delayMillis: Long,
) {
    IMMEDIATE("immediate", 0L),
    AFTER_30_SECONDS("30s", 30_000L),
    AFTER_1_MINUTE("1m", 60_000L),
    AFTER_5_MINUTES("5m", 300_000L);

    companion object {
        fun fromStorageKey(key: String?): AppLockTimeout =
            entries.firstOrNull { it.storageKey == key } ?: IMMEDIATE
    }
}

data class AppLockSettingsSnapshot(
    val isAppLockEnabled: Boolean = false,
    val isPinConfigured: Boolean = false,
    val biometricEnabled: Boolean = false,
    val hideInRecents: Boolean = false,
    val lockTimeout: AppLockTimeout = AppLockTimeout.IMMEDIATE,
    val failedAttempts: Int = 0,
    val lockoutRemainingSeconds: Int = 0,
)

sealed interface PinVerifyResult {
    data object Verified : PinVerifyResult
    data object NotConfigured : PinVerifyResult
    data class Invalid(val attemptsRemaining: Int) : PinVerifyResult
    data class LockedOut(val remainingSeconds: Int) : PinVerifyResult
}

class AppLockManager(
    private val prefs: SharedPreferences,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val elapsedClockMillis: () -> Long = { SystemClock.elapsedRealtime() },
    private val secureRandom: SecureRandom = SecureRandom(),
) {

    fun snapshot(): AppLockSettingsSnapshot {
        val now = clockMillis()
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        val remainingSec = if (lockoutUntil > now) {
            ((lockoutUntil - now + 999L) / 1000L).toInt().coerceAtLeast(1)
        } else {
            0
        }
        return AppLockSettingsSnapshot(
            isAppLockEnabled = isAppLockEnabled(),
            isPinConfigured = isPinConfigured(),
            biometricEnabled = isBiometricEnabled(),
            hideInRecents = isHideInRecentsEnabled(),
            lockTimeout = getLockTimeout(),
            failedAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0),
            lockoutRemainingSeconds = remainingSec,
        )
    }

    fun isPinConfigured(): Boolean =
        !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_PIN_SALT, null).isNullOrBlank()

    fun hasUnlockMethodConfigured(): Boolean = isPinConfigured() || isBiometricEnabled()

    fun isAppLockEnabled(): Boolean {
        if (!hasUnlockMethodConfigured()) return false
        return if (prefs.contains(KEY_APP_LOCK_ENABLED)) {
            prefs.getBoolean(KEY_APP_LOCK_ENABLED, true)
        } else {
            true
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_APP_LOCK_ENABLED, enabled)
            .apply()
    }

    fun isBiometricEnabled(): Boolean =
        prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)

    fun isHideInRecentsEnabled(): Boolean =
        prefs.getBoolean(KEY_HIDE_IN_RECENTS, false)

    fun getLockTimeout(): AppLockTimeout =
        AppLockTimeout.fromStorageKey(prefs.getString(KEY_LOCK_TIMEOUT, null))

    fun setLockTimeout(timeout: AppLockTimeout) {
        prefs.edit()
            .putString(KEY_LOCK_TIMEOUT, timeout.storageKey)
            .apply()
    }

    fun shouldLockOnForeground(
        wasBackgrounded: Boolean,
        backgroundedAtElapsedMs: Long,
        nowElapsedMs: Long = elapsedClockMillis(),
    ): Boolean {
        if (!wasBackgrounded || !isAppLockEnabled()) return false
        val delayMs = getLockTimeout().delayMillis
        if (delayMs <= 0L) return true
        if (backgroundedAtElapsedMs <= 0L) return true
        return (nowElapsedMs - backgroundedAtElapsedMs) >= delayMs
    }

    fun setPin(pin: String): Boolean {
        if (!isValidPinFormat(pin)) return false
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val hash = pbkdf2(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .putBoolean(KEY_APP_LOCK_ENABLED, true)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
            .apply()
        return true
    }

    fun disablePin() {
        val editor = prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        if (!isBiometricEnabled()) {
            editor.putBoolean(KEY_APP_LOCK_ENABLED, false)
        }
        editor.apply()
    }

    fun setBiometricEnabled(enabled: Boolean) {
        val editor = prefs.edit()
            .putBoolean(KEY_BIOMETRIC_ENABLED, enabled)
        if (enabled) {
            editor.putBoolean(KEY_APP_LOCK_ENABLED, true)
        } else if (!isPinConfigured()) {
            editor.putBoolean(KEY_APP_LOCK_ENABLED, false)
        }
        editor.apply()
    }

    fun setHideInRecents(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_IN_RECENTS, enabled).apply()
    }

    fun verifyPin(pin: String): PinVerifyResult {
        if (!isPinConfigured()) return PinVerifyResult.NotConfigured
        val now = clockMillis()
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        if (lockoutUntil > now) {
            val remainingSec = ((lockoutUntil - now + 999L) / 1000L).toInt().coerceAtLeast(1)
            return PinVerifyResult.LockedOut(remainingSec)
        }

        val saltB64 = prefs.getString(KEY_PIN_SALT, null)
        val hashB64 = prefs.getString(KEY_PIN_HASH, null)
        if (saltB64.isNullOrBlank() || hashB64.isNullOrBlank()) {
            return PinVerifyResult.NotConfigured
        }
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull()
            ?: return PinVerifyResult.NotConfigured
        val expectedHash = runCatching { Base64.decode(hashB64, Base64.NO_WRAP) }.getOrNull()
            ?: return PinVerifyResult.NotConfigured

        val candidateHash = pbkdf2(pin, salt)
        return if (MessageDigest.isEqual(candidateHash, expectedHash)) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            PinVerifyResult.Verified
        } else {
            val previousAttempts = if (lockoutUntil in 1L..now) 0 else prefs.getInt(KEY_FAILED_ATTEMPTS, 0)
            val newAttempts = previousAttempts + 1
            if (newAttempts >= MAX_ATTEMPTS_BEFORE_COOLDOWN) {
                prefs.edit()
                    .putInt(KEY_FAILED_ATTEMPTS, newAttempts)
                    .putLong(KEY_LOCKOUT_UNTIL_MS, now + COOLDOWN_MILLIS)
                    .apply()
                PinVerifyResult.LockedOut((COOLDOWN_MILLIS / 1000L).toInt())
            } else {
                prefs.edit()
                    .putInt(KEY_FAILED_ATTEMPTS, newAttempts)
                    .apply()
                PinVerifyResult.Invalid(MAX_ATTEMPTS_BEFORE_COOLDOWN - newAttempts)
            }
        }
    }

    fun markBiometricVerified() {
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
            .apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun pbkdf2(pin: String, salt: ByteArray): ByteArray {
        val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return factory.generateSecret(spec).encoded
    }

    companion object {
        private const val PREFS_NAME = "cyclecare_app_lock"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled_v1"
        private const val KEY_PIN_SALT = "pin_salt_v1"
        private const val KEY_PIN_HASH = "pin_hash_v1"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled_v1"
        private const val KEY_HIDE_IN_RECENTS = "hide_in_recents_v1"
        private const val KEY_LOCK_TIMEOUT = "background_lock_timeout_v1"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts_v1"
        private const val KEY_LOCKOUT_UNTIL_MS = "lockout_until_ms_v1"

        private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val PBKDF2_ITERATIONS = 120_000
        private const val SALT_BYTES = 16
        private const val KEY_LENGTH_BITS = 256
        const val MAX_ATTEMPTS_BEFORE_COOLDOWN = 5
        const val COOLDOWN_MILLIS = 30_000L

        fun isValidPinFormat(pin: String): Boolean =
            pin.length in 4..8 && pin.all { it in '0'..'9' }

        fun from(context: Context): AppLockManager {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return AppLockManager(prefs = prefs)
        }
    }
}
