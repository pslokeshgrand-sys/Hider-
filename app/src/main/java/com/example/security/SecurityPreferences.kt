package com.example.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64

/**
 * Stores security credentials exclusively wrapped with Android Keystore AES-256-GCM
 * or PBKDF2-HMAC-SHA256 hashes. No plaintext PINs or raw encryption keys are ever written.
 */
class SecurityPreferences(
    context: Context,
    private val keystoreManager: KeystoreManager
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val isPinConfigured: Boolean
        get() = prefs.contains(KEY_PIN_HASH) && prefs.contains(KEY_PIN_SALT)

    val failedAttempts: Int
        get() = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)

    val lockoutUntilEpochMs: Long
        get() = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)

    fun savePin(pin: String) {
        val salt = CryptoEngine.generateSaltBytes(16)
        val hash = CryptoEngine.hashPin(pin, salt)
        val wrappedHash = keystoreManager.encryptToBase64(hash)
        prefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, wrappedHash)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
        hash.fill(0)
    }

    fun verifyPin(pin: String): Boolean {
        val saltEncoded = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val wrappedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val salt = Base64.decode(saltEncoded, Base64.NO_WRAP)
        val expectedHash = try {
            keystoreManager.decryptFromBase64(wrappedHash)
        } catch (_: Exception) {
            return false
        }
        val ok = CryptoEngine.verifyPin(pin, salt, expectedHash)
        expectedHash.fill(0)
        return ok
    }

    fun recordFailedAttempt(): Long {
        val next = failedAttempts + 1
        val lockoutMs = when {
            next >= 8 -> System.currentTimeMillis() + 60_000L
            next >= 5 -> System.currentTimeMillis() + 30_000L
            else -> 0L
        }
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, next)
            .putLong(KEY_LOCKOUT_UNTIL, lockoutMs)
            .apply()
        return lockoutMs
    }

    fun resetFailedAttempts() {
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
    }

    /**
     * Retrieves or generates the 256-bit Data Encryption Key (DEK) wrapped by the
     * Android Keystore master key.
     */
    fun getOrCreateVaultDekBytes(): ByteArray {
        val wrapped = prefs.getString(KEY_WRAPPED_DEK, null)
        if (wrapped != null) {
            return keystoreManager.decryptFromBase64(wrapped)
        }
        val freshDek = CryptoEngine.generateKeyBytes()
        prefs.edit()
            .putString(KEY_WRAPPED_DEK, keystoreManager.encryptToBase64(freshDek))
            .apply()
        return freshDek
    }

    fun getOrCreateRecoveryKeyPhrase(): String {
        val wrapped = prefs.getString(KEY_WRAPPED_RECOVERY, null)
        if (wrapped != null) {
            return keystoreManager.decryptString(wrapped)
        }
        val phrase = CryptoEngine.generateRecoveryKeyPhrase()
        saveRecoveryKeyPhrase(phrase)
        return phrase
    }

    fun saveRecoveryKeyPhrase(phrase: String) {
        prefs.edit()
            .putString(KEY_WRAPPED_RECOVERY, keystoreManager.encryptString(phrase))
            .apply()
    }

    fun saveConnectedGoogleAccount(email: String?, displayName: String?) {
        prefs.edit().apply {
            if (email.isNullOrBlank()) {
                remove(KEY_GOOGLE_EMAIL)
                remove(KEY_GOOGLE_NAME)
            } else {
                putString(KEY_GOOGLE_EMAIL, keystoreManager.encryptString(email))
                if (!displayName.isNullOrBlank()) {
                    putString(KEY_GOOGLE_NAME, keystoreManager.encryptString(displayName))
                } else {
                    remove(KEY_GOOGLE_NAME)
                }
            }
        }.apply()
    }

    fun getConnectedGoogleEmail(): String? {
        val enc = prefs.getString(KEY_GOOGLE_EMAIL, null) ?: return null
        return runCatching { keystoreManager.decryptString(enc) }.getOrNull()
    }

    fun getConnectedGoogleName(): String? {
        val enc = prefs.getString(KEY_GOOGLE_NAME, null) ?: return null
        return runCatching { keystoreManager.decryptString(enc) }.getOrNull()
    }

    fun markRecoveryKeyAcknowledged(acknowledged: Boolean) {
        prefs.edit().putBoolean(KEY_RECOVERY_ACK, acknowledged).apply()
    }

    val isRecoveryKeyAcknowledged: Boolean
        get() = prefs.getBoolean(KEY_RECOVERY_ACK, false)

    companion object {
        private const val PREFS_NAME = "glass_vault_security_prefs"
        private const val KEY_PIN_SALT = "pin_salt_v1"
        private const val KEY_PIN_HASH = "pin_hash_wrapped_v1"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until_ms"
        private const val KEY_WRAPPED_DEK = "vault_dek_wrapped_v1"
        private const val KEY_WRAPPED_RECOVERY = "recovery_phrase_wrapped_v1"
        private const val KEY_GOOGLE_EMAIL = "google_email_wrapped_v1"
        private const val KEY_GOOGLE_NAME = "google_name_wrapped_v1"
        private const val KEY_RECOVERY_ACK = "recovery_ack_v1"
    }
}
