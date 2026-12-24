package com.example.security

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure cryptographic primitives for Glass Vault:
 * - AES-256-GCM authenticated encryption for blobs and chunked streams (safe for large videos).
 * - PBKDF2-HMAC-SHA256 PIN hashing and recovery key derivation.
 * - SHA-256 deduplication checksums.
 * - Constant-time byte array comparison.
 */
object CryptoEngine {

    private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PIN_ITERATIONS = 120_000
    private const val RECOVERY_ITERATIONS = 150_000
    private const val CHUNK_SIZE = 64 * 1024 // 64 KiB encrypted frames

    // Magic header: "GVEC" + version byte (0x01)
    private val STREAM_MAGIC = byteArrayOf('G'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte(), 'C'.code.toByte(), 1)
    private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // unambiguous base32-like

    private val secureRandom = SecureRandom()

    fun generateKeyBytes(): ByteArray = ByteArray(KEY_BITS / 8).also { secureRandom.nextBytes(it) }

    fun generateSaltBytes(length: Int = 16): ByteArray = ByteArray(length).also { secureRandom.nextBytes(it) }

    fun keyFromBytes(keyBytes: ByteArray): SecretKey {
        require(keyBytes.size == 32) { "AES-256 key must be 32 bytes" }
        return SecretKeySpec(keyBytes, "AES")
    }

    /**
     * Generates a human-friendly 24-character recovery key formatted as XXXX-XXXX-XXXX-XXXX-XXXX-XXXX.
     * Offers ~120 bits of entropy with unambiguous characters.
     */
    fun generateRecoveryKeyPhrase(): String {
        val chars = CharArray(24) {
            RECOVERY_ALPHABET[secureRandom.nextInt(RECOVERY_ALPHABET.length)]
        }
        return chars.toList().chunked(4).joinToString("-") { it.joinToString("") }
    }

    fun normalizeRecoveryKey(input: String): String =
        input.uppercase().filter { it in RECOVERY_ALPHABET }

    fun isValidRecoveryKey(input: String): Boolean =
        normalizeRecoveryKey(input).length >= 16

    fun deriveKeyFromRecoveryPhrase(phrase: String, salt: ByteArray): ByteArray {
        val normalized = normalizeRecoveryKey(phrase)
        require(normalized.length >= 16) { "Recovery key is too short" }
        val spec = PBEKeySpec(normalized.toCharArray(), salt, RECOVERY_ITERATIONS, KEY_BITS)
        return SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
    }

    fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PIN_ITERATIONS, KEY_BITS)
        return SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
    }

    fun verifyPin(pin: String, salt: ByteArray, expectedHash: ByteArray): Boolean {
        val computed = hashPin(pin, salt)
        val match = MessageDigest.isEqual(computed, expectedHash)
        computed.fill(0)
        return match
    }

    fun encryptBytes(plaintext: ByteArray, key: SecretKey): ByteArray {
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)
        return ByteArray(iv.size + ciphertext.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(ciphertext, 0, this, iv.size, ciphertext.size)
        }
    }

    fun decryptBytes(payload: ByteArray, key: SecretKey): ByteArray {
        require(payload.size > GCM_IV_BYTES + 16) { "Encrypted payload is truncated or invalid" }
        val iv = payload.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = payload.copyOfRange(GCM_IV_BYTES, payload.size)
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    /**
     * Encrypts a stream using authenticated 64 KiB AES-256-GCM chunks with unique per-chunk IVs
     * and AAD binding each chunk index to prevent reordering/truncation attacks.
     */
    fun encryptStream(input: InputStream, output: OutputStream, key: SecretKey): Long {
        val dataOut = DataOutputStream(output)
        dataOut.write(STREAM_MAGIC)
        val buffer = ByteArray(CHUNK_SIZE)
        var chunkIndex = 0
        var totalPlainBytes = 0L

        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            totalPlainBytes += read
            val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance(AES_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(intToBytes(chunkIndex))
            val encryptedChunk = cipher.doFinal(buffer, 0, read)
            dataOut.writeInt(encryptedChunk.size)
            dataOut.write(iv)
            dataOut.write(encryptedChunk)
            chunkIndex++
        }
        // EOF sentinel chunk length = -1 followed by encrypted chunk count for truncation detection
        dataOut.writeInt(-1)
        dataOut.writeInt(chunkIndex)
        dataOut.flush()
        buffer.fill(0)
        return totalPlainBytes
    }

    fun decryptStream(input: InputStream, output: OutputStream, key: SecretKey): Long {
        val dataIn = DataInputStream(input)
        val magic = ByteArray(STREAM_MAGIC.size)
        dataIn.readFully(magic)
        require(magic.contentEquals(STREAM_MAGIC)) { "Unsupported or corrupted encrypted file format" }

        var expectedChunkIndex = 0
        var totalDecrypted = 0L
        val iv = ByteArray(GCM_IV_BYTES)

        while (true) {
            val chunkLength = dataIn.readInt()
            if (chunkLength == -1) {
                val recordedCount = dataIn.readInt()
                require(recordedCount == expectedChunkIndex) { "Encrypted stream truncated or tampered" }
                break
            }
            require(chunkLength in 17..(CHUNK_SIZE + 1024)) { "Invalid encrypted chunk size" }
            dataIn.readFully(iv)
            val encryptedChunk = ByteArray(chunkLength)
            dataIn.readFully(encryptedChunk)
            val cipher = Cipher.getInstance(AES_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(intToBytes(expectedChunkIndex))
            val plainChunk = cipher.doFinal(encryptedChunk)
            output.write(plainChunk)
            totalDecrypted += plainChunk.size
            plainChunk.fill(0)
            expectedChunkIndex++
        }
        output.flush()
        return totalDecrypted
    }

    /**
     * Encrypts a stream for cloud backup using a key derived from the user's recovery phrase
     * and embeds the random 16-byte salt right after the header.
     */
    fun encryptForCloudBackup(
        input: InputStream,
        output: OutputStream,
        recoveryPhrase: String
    ): Long {
        val salt = generateSaltBytes(16)
        val key = keyFromBytes(deriveKeyFromRecoveryPhrase(recoveryPhrase, salt))
        output.write("GVCB".toByteArray(Charsets.US_ASCII))
        output.write(salt)
        return encryptStream(input, output, key)
    }

    fun decryptFromCloudBackup(
        input: InputStream,
        output: OutputStream,
        recoveryPhrase: String
    ): Long {
        val header = ByteArray(4)
        DataInputStream(input).readFully(header)
        require(header.contentEquals("GVCB".toByteArray(Charsets.US_ASCII))) {
            "Not a valid Glass Vault cloud backup archive"
        }
        val salt = ByteArray(16)
        DataInputStream(input).readFully(salt)
        val key = keyFromBytes(deriveKeyFromRecoveryPhrase(recoveryPhrase, salt))
        return decryptStream(input, output, key)
    }

    fun sha256Hex(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun decryptStreamToBytes(input: InputStream, key: SecretKey): ByteArray {
        val out = ByteArrayOutputStream()
        decryptStream(input, out, key)
        return out.toByteArray()
    }

    private fun intToBytes(value: Int): ByteArray = byteArrayOf(
        (value ushr 24).toByte(),
        (value ushr 16).toByte(),
        (value ushr 8).toByte(),
        value.toByte()
    )
}
