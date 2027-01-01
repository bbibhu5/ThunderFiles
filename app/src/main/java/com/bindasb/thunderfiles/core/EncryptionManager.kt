package com.bindasb.thunderfiles.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM File Vault (.tfe) with PBKDF2-HMAC-SHA256 key derivation.
 * File layout: [4-byte magic "TFE1"][16-byte salt][12-byte IV][ciphertext + GCM auth tag]
 */
class EncryptionManager {

    companion object {
        private val MAGIC = byteArrayOf('T'.code.toByte(), 'F'.code.toByte(), 'E'.code.toByte(), '1'.code.toByte())
        private const val SALT_LEN = 16
        private const val IV_LEN = 12
        private const val ITERATIONS = 65_536
        private const val KEY_BITS = 256
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    suspend fun encryptFile(inputPath: String, password: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(inputPath)
            if (!src.exists() || src.isDirectory) throw IllegalArgumentException("Select a valid file to encrypt")
            val dst = File(src.parentFile, "${src.name}.tfe")
            val rng = SecureRandom()
            val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
            val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
            val key = deriveKey(password, salt)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(src.readBytes())

            dst.outputStream().buffered().use { out ->
                out.write(MAGIC)
                out.write(salt)
                out.write(iv)
                out.write(encrypted)
            }
            dst
        }
    }

    suspend fun decryptFile(inputPath: String, password: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(inputPath)
            val raw = src.readBytes()
            if (raw.size < 4 + SALT_LEN + IV_LEN + 16) {
                throw IllegalArgumentException("Invalid or corrupted .tfe vault file")
            }
            val header = raw.copyOfRange(0, 4)
            if (!header.contentEquals(MAGIC)) {
                throw IllegalArgumentException("Unrecognized vault header")
            }
            val salt = raw.copyOfRange(4, 4 + SALT_LEN)
            val iv = raw.copyOfRange(4 + SALT_LEN, 4 + SALT_LEN + IV_LEN)
            val ciphertext = raw.copyOfRange(4 + SALT_LEN + IV_LEN, raw.size)

            val key = deriveKey(password, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val plain = cipher.doFinal(ciphertext)

            val outName = src.name.removeSuffix(".tfe").ifEmpty { "${src.name}.decrypted" }
            val dst = File(src.parentFile, outName)
            dst.writeBytes(plain)
            dst
        }
    }
}
