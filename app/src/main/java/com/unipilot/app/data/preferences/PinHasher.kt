package com.unipilot.app.data.preferences

import java.security.MessageDigest
import java.security.SecureRandom

object PinHasher {
    private const val SALT_BYTES = 16
    private const val HASH_ALGORITHM = "SHA-256"
    private const val SEPARATOR = ":"
    private val secureRandom = SecureRandom()

    fun isValidPinFormat(rawPin: String): Boolean =
        rawPin.length == 4 && rawPin.all { it.isDigit() }

    fun hashPin(rawPin: String): String {
        require(isValidPinFormat(rawPin)) { "Supervisor PIN must be exactly 4 numeric digits." }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        return hashPinWithSalt(rawPin, salt)
    }

    internal fun hashPinWithSalt(rawPin: String, salt: ByteArray): String {
        val digest = computeDigest(rawPin, salt)
        return "${salt.toHex()}$SEPARATOR${digest.toHex()}"
    }

    fun verifyPin(rawPin: String, storedSaltedHash: String): Boolean {
        if (!isValidPinFormat(rawPin) || storedSaltedHash.isBlank()) return false
        val parts = storedSaltedHash.split(SEPARATOR)
        if (parts.size != 2) return false
        val salt = parts[0].fromHexOrNull() ?: return false
        val expectedHash = parts[1].fromHexOrNull() ?: return false
        val actualHash = computeDigest(rawPin, salt)
        return MessageDigest.isEqual(actualHash, expectedHash)
    }

    private fun computeDigest(rawPin: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance(HASH_ALGORITHM)
        digest.update(salt)
        digest.update(rawPin.toByteArray(Charsets.UTF_8))
        return digest.digest()
    }

    private fun ByteArray.toHex(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xFF) }

    private fun String.fromHexOrNull(): ByteArray? {
        if (length % 2 != 0 || isEmpty()) return null
        return try {
            ByteArray(length / 2) { index ->
                substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
