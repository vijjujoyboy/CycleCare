package com.example.infrastructure.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface AesKeyWrapper {
    fun wrap(plaintext: ByteArray): WrappedSecret
    fun unwrap(wrapped: WrappedSecret): ByteArray
    fun deleteKey()
}

data class WrappedSecret(
    val iv: ByteArray,
    val ciphertext: ByteArray,
)

class AndroidKeystoreAesWrapper(
    private val alias: String = KEY_ALIAS,
) : AesKeyWrapper {

    override fun wrap(plaintext: ByteArray): WrappedSecret {
        val secretKey = getOrCreateKeyStoreKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val ciphertext = cipher.doFinal(plaintext)
        return WrappedSecret(iv = cipher.iv, ciphertext = ciphertext)
    }

    override fun unwrap(wrapped: WrappedSecret): ByteArray {
        val secretKey = getOrCreateKeyStoreKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, wrapped.iv))
        return cipher.doFinal(wrapped.ciphertext)
    }

    override fun deleteKey() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
        }
    }

    private fun getOrCreateKeyStoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "cyclecare_room_db_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}

class DatabaseKeyManager(
    private val prefs: SharedPreferences,
    private val wrapper: AesKeyWrapper = AndroidKeystoreAesWrapper(),
    private val secureRandom: SecureRandom = SecureRandom(),
) {
    @Synchronized
    fun getOrCreateHexPassphrase(): String {
        val wrappedCipherB64 = prefs.getString(KEY_WRAPPED_SECRET, null)
        val wrappedIvB64 = prefs.getString(KEY_WRAPPED_IV, null)
        if (!wrappedCipherB64.isNullOrBlank() && !wrappedIvB64.isNullOrBlank()) {
            val unwrapped = runCatching {
                val iv = Base64.decode(wrappedIvB64, Base64.NO_WRAP)
                val ciphertext = Base64.decode(wrappedCipherB64, Base64.NO_WRAP)
                val rawKey = wrapper.unwrap(WrappedSecret(iv = iv, ciphertext = ciphertext))
                require(rawKey.size == DB_KEY_BYTES) { "Unexpected DB key length." }
                toLowerHex(rawKey)
            }.getOrNull()
            if (unwrapped != null) {
                return unwrapped
            }
        }

        val freshRawKey = ByteArray(DB_KEY_BYTES).also { secureRandom.nextBytes(it) }
        val wrapped = wrapper.wrap(freshRawKey)
        prefs.edit()
            .putString(KEY_WRAPPED_IV, Base64.encodeToString(wrapped.iv, Base64.NO_WRAP))
            .putString(KEY_WRAPPED_SECRET, Base64.encodeToString(wrapped.ciphertext, Base64.NO_WRAP))
            .apply()
        return toLowerHex(freshRawKey)
    }

    fun getOrCreateDatabasePassphraseBytes(): ByteArray =
        getOrCreateHexPassphrase().toByteArray(Charsets.UTF_8)

    fun hasProvisionedKey(): Boolean =
        !prefs.getString(KEY_WRAPPED_SECRET, null).isNullOrBlank() &&
            !prefs.getString(KEY_WRAPPED_IV, null).isNullOrBlank()

    fun clearKeys() {
        prefs.edit().clear().apply()
        wrapper.deleteKey()
    }

    companion object {
        private const val PREFS_NAME = "cyclecare_keystore_vault"
        private const val KEY_WRAPPED_SECRET = "wrapped_db_secret_v1"
        private const val KEY_WRAPPED_IV = "wrapped_db_iv_v1"
        private const val DB_KEY_BYTES = 32
        private val SQLITE_PLAINTEXT_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

        fun from(context: Context): DatabaseKeyManager {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return DatabaseKeyManager(prefs = prefs)
        }

        fun ensureSqlCipherLoaded() {
            System.loadLibrary("sqlcipher")
        }

        fun isPlaintextSqliteFile(file: File): Boolean {
            if (!file.exists() || !file.isFile || file.length() < SQLITE_PLAINTEXT_HEADER.size) {
                return false
            }
            return runCatching {
                file.inputStream().use { stream ->
                    val header = ByteArray(SQLITE_PLAINTEXT_HEADER.size)
                    val read = stream.read(header)
                    read == SQLITE_PLAINTEXT_HEADER.size && header.contentEquals(SQLITE_PLAINTEXT_HEADER)
                }
            }.getOrDefault(false)
        }

        fun migratePlaintextDatabaseIfNeeded(
            context: Context,
            databaseName: String,
            hexPassphrase: String,
        ) {
            val dbFile = context.applicationContext.getDatabasePath(databaseName)
            if (!isPlaintextSqliteFile(dbFile)) return

            ensureSqlCipherLoaded()
            val tempEncryptedFile = File(dbFile.parentFile, "$databaseName.enc_tmp")
            if (tempEncryptedFile.exists()) {
                tempEncryptedFile.delete()
            }

            val escapedPath = tempEncryptedFile.absolutePath.replace("'", "''")
            val escapedHex = hexPassphrase.replace("'", "''")
            val legacyDb = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                ByteArray(0),
                null,
                SQLiteDatabase.OPEN_READWRITE,
                null,
            )
            try {
                legacyDb.rawExecSQL("PRAGMA wal_checkpoint(FULL);")
                legacyDb.rawExecSQL("ATTACH DATABASE '$escapedPath' AS encrypted KEY '$escapedHex';")
                legacyDb.rawExecSQL("SELECT sqlcipher_export('encrypted');")
                legacyDb.rawExecSQL("DETACH DATABASE encrypted;")
            } finally {
                legacyDb.close()
            }

            if (tempEncryptedFile.exists() && tempEncryptedFile.length() > 0L) {
                deleteCompanionSqliteFiles(dbFile)
                if (dbFile.exists()) {
                    dbFile.delete()
                }
                val renamed = tempEncryptedFile.renameTo(dbFile)
                if (!renamed) {
                    tempEncryptedFile.copyTo(dbFile, overwrite = true)
                    tempEncryptedFile.delete()
                }
            }
        }

        fun deleteDatabaseAndCompanions(context: Context, databaseName: String) {
            val dbFile = context.applicationContext.getDatabasePath(databaseName)
            deleteCompanionSqliteFiles(dbFile)
            if (dbFile.exists()) {
                dbFile.delete()
            }
            val tempEnc = File(dbFile.parentFile, "$databaseName.enc_tmp")
            if (tempEnc.exists()) {
                tempEnc.delete()
            }
        }

        private fun deleteCompanionSqliteFiles(dbFile: File) {
            listOf("-wal", "-shm", "-journal").forEach { suffix ->
                val sidecar = File(dbFile.parentFile, "${dbFile.name}$suffix")
                if (sidecar.exists()) {
                    sidecar.delete()
                }
            }
        }

        internal fun toLowerHex(bytes: ByteArray): String {
            val chars = CharArray(bytes.size * 2)
            val hexDigits = "0123456789abcdef"
            bytes.forEachIndexed { idx, byte ->
                val v = byte.toInt() and 0xFF
                chars[idx * 2] = hexDigits[v ushr 4]
                chars[idx * 2 + 1] = hexDigits[v and 0x0F]
            }
            return String(chars)
        }
    }
}
