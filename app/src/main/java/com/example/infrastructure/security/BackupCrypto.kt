package com.example.infrastructure.security

import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed interface BackupDecryptResult {
    data class Success(val plaintextJson: String) : BackupDecryptResult
    data object NotEncryptedEnvelope : BackupDecryptResult
    data object UnsupportedFormat : BackupDecryptResult
    data object InvalidEnvelope : BackupDecryptResult
    data object WrongPassphraseOrCorrupted : BackupDecryptResult
}

object BackupCrypto {
    const val ENVELOPE_FORMAT_V1 = "cyclecare_encrypted_v1"
    const val KDF_NAME = "PBKDF2WithHmacSHA256"
    const val CIPHER_NAME = "AES-256-GCM"
    const val PBKDF2_ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128

    fun isEncryptedEnvelope(rawContent: String): Boolean {
        val trimmed = rawContent.trim()
        if (!trimmed.startsWith("{")) return false
        return runCatching {
            val obj = JSONObject(trimmed)
            obj.optString("format").startsWith("cyclecare_encrypted_")
        }.getOrDefault(false)
    }

    fun encrypt(plaintextJson: String, passphrase: String): String {
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty." }

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveAesKey(passphrase, salt, PBKDF2_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintextJson.toByteArray(Charsets.UTF_8))

        return JSONObject().apply {
            put("format", ENVELOPE_FORMAT_V1)
            put("kdf", KDF_NAME)
            put("iterations", PBKDF2_ITERATIONS)
            put("cipher", CIPHER_NAME)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        }.toString(2)
    }

    fun decrypt(envelopeString: String, passphrase: String): BackupDecryptResult {
        val trimmed = envelopeString.trim()
        if (!trimmed.startsWith("{")) return BackupDecryptResult.InvalidEnvelope

        val obj = runCatching { JSONObject(trimmed) }.getOrNull()
            ?: return BackupDecryptResult.InvalidEnvelope

        val format = obj.optString("format", "")
        if (format.isBlank()) {
            return BackupDecryptResult.NotEncryptedEnvelope
        }
        if (format != ENVELOPE_FORMAT_V1) {
            return BackupDecryptResult.UnsupportedFormat
        }
        val kdf = obj.optString("kdf", "")
        val cipherName = obj.optString("cipher", "")
        val iterations = obj.optInt("iterations", -1)
        if (kdf != KDF_NAME || cipherName != CIPHER_NAME || iterations !in 10_000..1_000_000) {
            return BackupDecryptResult.UnsupportedFormat
        }

        val saltB64 = obj.optString("salt", "")
        val ivB64 = obj.optString("iv", "")
        val cipherB64 = obj.optString("ciphertext", "")
        if (saltB64.isBlank() || ivB64.isBlank() || cipherB64.isBlank()) {
            return BackupDecryptResult.InvalidEnvelope
        }

        val salt = runCatching { Base64.decode(saltB64, Base64.DEFAULT) }.getOrNull()
            ?: return BackupDecryptResult.InvalidEnvelope
        val iv = runCatching { Base64.decode(ivB64, Base64.DEFAULT) }.getOrNull()
            ?: return BackupDecryptResult.InvalidEnvelope
        val ciphertext = runCatching { Base64.decode(cipherB64, Base64.DEFAULT) }.getOrNull()
            ?: return BackupDecryptResult.InvalidEnvelope

        if (salt.size < 8 || iv.size != IV_BYTES || ciphertext.size < 16) {
            return BackupDecryptResult.InvalidEnvelope
        }

        return try {
            val key = deriveAesKey(passphrase, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            val plaintextBytes = cipher.doFinal(ciphertext)
            BackupDecryptResult.Success(String(plaintextBytes, Charsets.UTF_8))
        } catch (_: AEADBadTagException) {
            BackupDecryptResult.WrongPassphraseOrCorrupted
        } catch (_: Exception) {
            BackupDecryptResult.WrongPassphraseOrCorrupted
        }
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance(KDF_NAME)
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        val secret = factory.generateSecret(spec)
        return SecretKeySpec(secret.encoded, "AES")
    }
}
