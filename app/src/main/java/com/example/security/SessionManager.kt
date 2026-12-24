package com.example.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.crypto.SecretKey

/**
 * Manages the active unlocked vault session in memory only.
 * Zeroes the active key bytes when locked or auto-locked after background timeout.
 */
class SessionManager(
    private val securityPreferences: SecurityPreferences
) {
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    @Volatile
    private var activeDekBytes: ByteArray? = null

    @Volatile
    private var backgroundTimestampMs: Long = 0L

    fun unlock(): SecretKey {
        val bytes = securityPreferences.getOrCreateVaultDekBytes()
        activeDekBytes = bytes
        backgroundTimestampMs = 0L
        _isUnlocked.value = true
        return CryptoEngine.keyFromBytes(bytes)
    }

    fun getActiveKeyOrNull(): SecretKey? {
        val bytes = activeDekBytes ?: return null
        return CryptoEngine.keyFromBytes(bytes)
    }

    fun requireActiveKey(): SecretKey =
        getActiveKeyOrNull() ?: throw IllegalStateException("Vault session is locked")

    fun lock() {
        activeDekBytes?.fill(0)
        activeDekBytes = null
        _isUnlocked.value = false
    }

    fun onAppBackgrounded() {
        if (_isUnlocked.value) {
            backgroundTimestampMs = System.currentTimeMillis()
        }
    }

    fun onAppForegrounded(autoLockSeconds: Int) {
        if (!_isUnlocked.value) return
        val bgAt = backgroundTimestampMs
        backgroundTimestampMs = 0L
        if (bgAt == 0L) return
        if (autoLockSeconds == 0) {
            lock()
            return
        }
        val elapsedSec = (System.currentTimeMillis() - bgAt) / 1000L
        if (elapsedSec >= autoLockSeconds) {
            lock()
        }
    }
}
