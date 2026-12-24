package com.example

import com.example.security.CryptoEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.crypto.AEADBadTagException

class CryptoEngineTest {

    @Test
    fun aesGcmBytesRoundTripAndTamperRejection() {
        val key = CryptoEngine.keyFromBytes(CryptoEngine.generateKeyBytes())
        val wrongKey = CryptoEngine.keyFromBytes(CryptoEngine.generateKeyBytes())
        val plaintext = "Glass Vault ultra-private secret payload 12345!".toByteArray(Charsets.UTF_8)

        val encrypted = CryptoEngine.encryptBytes(plaintext, key)
        assertFalse(encrypted.contentEquals(plaintext))

        val decrypted = CryptoEngine.decryptBytes(encrypted, key)
        assertArrayEquals(plaintext, decrypted)

        var threw = false
        try {
            CryptoEngine.decryptBytes(encrypted, wrongKey)
        } catch (_: AEADBadTagException) {
            threw = true
        }
        assertTrue("Decryption with wrong key must throw AEADBadTagException", threw)
    }

    @Test
    fun chunkedStreamEncryptionHandlesMultipleChunks() {
        val key = CryptoEngine.keyFromBytes(CryptoEngine.generateKeyBytes())
        // > 2 chunks of 64 KiB
        val largeData = ByteArray(150_000) { (it * 31).toByte() }
        val encOut = ByteArrayOutputStream()
        val encryptedPlainCount = CryptoEngine.encryptStream(ByteArrayInputStream(largeData), encOut, key)
        assertEquals(largeData.size.toLong(), encryptedPlainCount)

        val decOut = ByteArrayOutputStream()
        val decryptedCount = CryptoEngine.decryptStream(ByteArrayInputStream(encOut.toByteArray()), decOut, key)
        assertEquals(largeData.size.toLong(), decryptedCount)
        assertArrayEquals(largeData, decOut.toByteArray())
    }

    @Test
    fun cloudBackupRecoveryKeyRoundTripAndWrongKeyFails() {
        val recoveryKey = CryptoEngine.generateRecoveryKeyPhrase()
        assertTrue(CryptoEngine.isValidRecoveryKey(recoveryKey))
        val otherKey = CryptoEngine.generateRecoveryKeyPhrase()

        val payload = "Encrypted cloud media manifest & bytes".repeat(40).toByteArray(Charsets.UTF_8)
        val cloudBlob = ByteArrayOutputStream()
        CryptoEngine.encryptForCloudBackup(ByteArrayInputStream(payload), cloudBlob, recoveryKey)

        val restored = ByteArrayOutputStream()
        // Verify case-insensitive / hyphen-agnostic recovery key works
        CryptoEngine.decryptFromCloudBackup(
            ByteArrayInputStream(cloudBlob.toByteArray()),
            restored,
            recoveryKey.lowercase().replace("-", " ")
        )
        assertArrayEquals(payload, restored.toByteArray())

        var failed = false
        try {
            CryptoEngine.decryptFromCloudBackup(
                ByteArrayInputStream(cloudBlob.toByteArray()),
                ByteArrayOutputStream(),
                otherKey
            )
        } catch (_: Exception) {
            failed = true
        }
        assertTrue("Cloud archive must fail to decrypt with a different recovery key", failed)
    }

    @Test
    fun pinHashingUsesSaltAndConstantTimeVerify() {
        val salt = CryptoEngine.generateSaltBytes()
        val hash = CryptoEngine.hashPin("482913", salt)
        assertTrue(CryptoEngine.verifyPin("482913", salt, hash))
        assertFalse(CryptoEngine.verifyPin("482914", salt, hash))
    }

    @Test
    fun sha256ChecksumIsDeterministic() {
        val data = "duplicate-check-photo-bytes".toByteArray(Charsets.UTF_8)
        val h1 = CryptoEngine.sha256Hex(ByteArrayInputStream(data))
        val h2 = CryptoEngine.sha256Hex(data)
        assertEquals(h1, h2)
        assertEquals(64, h1.length)
    }
}
