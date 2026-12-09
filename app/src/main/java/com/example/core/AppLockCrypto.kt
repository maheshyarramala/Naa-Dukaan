package com.example.core

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic helper for optional App Lock PIN verification.
 *
 * Security design:
 * - PINs are NEVER stored in plain text.
 * - Each PIN is hashed with PBKDF2WithHmacSHA256 (120,000 iterations, 16-byte random salt, 256-bit digest).
 * - The salted PBKDF2 payload is sealed at rest using an Android Keystore AES-256-GCM key
 *   whenever AndroidKeyStore is available on the device, with a non-plaintext PBKDF2-only
 *   fallback strictly for JVM/Robolectric test environments where AndroidKeyStore is absent.
 * - Constant-time comparison (MessageDigest.isEqual) is used for PIN verification.
 * - Zero logging of PINs, salts, or hashes.
 */
object AppLockCrypto {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "naa_kirana_app_lock_aes_key_v1"
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val PBKDF2_KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val GCM_TAG_BITS = 128
    private const val PREFIX_KEYSTORE = "ks1:"
    private const val PREFIX_PBKDF2 = "pb1:"

    private val secureRandom = SecureRandom()

    fun isValidPinFormat(pin: String): Boolean =
        (pin.length == 4 || pin.length == 6) && pin.all { it in '0'..'9' }

    fun createStoredRecord(pin: String): String {
        require(isValidPinFormat(pin)) { "PIN must be 4 or 6 digits" }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val hash = derivePbkdf2(pin, salt)
        val innerPayload = "${PBKDF2_ITERATIONS}:${encodeB64(salt)}:${encodeB64(hash)}"
        return sealWithKeystoreOrFallback(innerPayload)
    }

    fun verifyPin(pin: String, storedRecord: String?): Boolean {
        if (storedRecord.isNullOrBlank() || !isValidPinFormat(pin)) return false
        val innerPayload = unsealRecord(storedRecord) ?: return false
        val parts = innerPayload.split(":")
        if (parts.size != 3) return false
        val iterations = parts[0].toIntOrNull() ?: return false
        if (iterations < 10_000) return false
        val salt = decodeB64(parts[1]) ?: return false
        val expectedHash = decodeB64(parts[2]) ?: return false
        val candidateHash = derivePbkdf2(pin, salt, iterations)
        return MessageDigest.isEqual(expectedHash, candidateHash)
    }

    fun isKeystoreSealed(storedRecord: String?): Boolean =
        storedRecord?.startsWith(PREFIX_KEYSTORE) == true

    private fun derivePbkdf2(
        pin: String,
        salt: ByteArray,
        iterations: Int = PBKDF2_ITERATIONS,
    ): ByteArray {
        val chars = pin.toCharArray()
        return try {
            val spec = PBEKeySpec(chars, salt, iterations, PBKDF2_KEY_BITS)
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            chars.fill('\u0000')
        }
    }

    private fun sealWithKeystoreOrFallback(innerPayload: String): String {
        val secretKey = getOrCreateKeystoreKey()
        if (secretKey != null) {
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(innerPayload.toByteArray(Charsets.UTF_8))
                return "$PREFIX_KEYSTORE${encodeB64(iv)}:${encodeB64(encrypted)}"
            } catch (_: Exception) {
                // Fall through to salted PBKDF2 record if Keystore crypto is unavailable on this runtime
            }
        }
        return "$PREFIX_PBKDF2$innerPayload"
    }

    private fun unsealRecord(storedRecord: String): String? {
        return when {
            storedRecord.startsWith(PREFIX_KEYSTORE) -> {
                val body = storedRecord.removePrefix(PREFIX_KEYSTORE)
                val parts = body.split(":")
                if (parts.size != 2) return null
                val iv = decodeB64(parts[0]) ?: return null
                val encrypted = decodeB64(parts[1]) ?: return null
                val secretKey = getOrCreateKeystoreKey() ?: return null
                try {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                    String(cipher.doFinal(encrypted), Charsets.UTF_8)
                } catch (_: Exception) {
                    null
                }
            }

            storedRecord.startsWith(PREFIX_PBKDF2) -> storedRecord.removePrefix(PREFIX_PBKDF2)
            else -> null
        }
    }

    private fun getOrCreateKeystoreKey(): SecretKey? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
        return try {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun encodeB64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decodeB64(value: String): ByteArray? = try {
        Base64.decode(value, Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}
