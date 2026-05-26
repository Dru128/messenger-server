package dev.dru128.messenger.server.core

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PasswordHashResult(
    val salt: String,
    val hash: String,
)

class PasswordHashService {
    private val secureRandom = SecureRandom()
    private val base64Encoder = Base64.getEncoder()
    private val base64Decoder = Base64.getDecoder()

    fun hashPassword(password: String): PasswordHashResult {
        val salt = ByteArray(SALT_SIZE_BYTES)
        secureRandom.nextBytes(salt)

        return PasswordHashResult(
            salt = base64Encoder.encodeToString(salt),
            hash = base64Encoder.encodeToString(hash(password, salt)),
        )
    }

    fun verifyPassword(
        password: String,
        saltBase64: String,
        hashBase64: String,
    ): Boolean {
        return runCatching {
            val salt = base64Decoder.decode(saltBase64)
            val expectedHash = base64Decoder.decode(hashBase64)
            val actualHash = hash(password, salt)

            MessageDigest.isEqual(expectedHash, actualHash)
        }.getOrDefault(false)
    }

    private fun hash(password: String, salt: ByteArray): ByteArray {
        val passwordChars = password.toCharArray()
        val keySpec = PBEKeySpec(passwordChars, salt, ITERATIONS, KEY_LENGTH_BITS)

        return try {
            SecretKeyFactory.getInstance(ALGORITHM)
                .generateSecret(keySpec)
                .encoded
        } finally {
            keySpec.clearPassword()
        }
    }

    companion object {
        private const val ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val SALT_SIZE_BYTES = 16
        private const val ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
    }
}
