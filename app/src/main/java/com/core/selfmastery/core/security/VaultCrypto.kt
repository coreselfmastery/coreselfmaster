package com.core.selfmastery.core.security

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Vault-grade crypto for the secure vault and the encrypted cloud sync.
 *
 * Design:
 *  - Key derivation: PBKDF2-HMAC-SHA256, 150,000 iterations, 128-bit random salt,
 *    256-bit key. The passphrase NEVER touches storage — only a random salt and
 *    one encrypted verifier string are stored, so a wrong passphrase is detected
 *    without ever saving anything usable to the attacker.
 *  - Payload: AES-256-GCM with a fresh 96-bit IV per encryption, IV prepended
 *    to the ciphertext. Format: base64(iv || ciphertext || tag).
 *  - Pure JVM crypto only — unit-testable without a device.
 */
object VaultCrypto {

    private const val ITERATIONS = 150_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    const val VERIFIER_PLAINTEXT = "CORE_VAULT_OK"

    /** Generates a fresh random salt, base64 encoded. */
    fun newSalt(): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        return encode(salt)
    }

    /** Derives the 256-bit AES key from passphrase + base64 salt. */
    fun deriveKey(passphrase: String, saltB64: String): SecretKeySpec {
        require(passphrase.isNotEmpty()) { "Passphrase is empty" }
        val salt = decode(saltB64.ifBlank { newSalt() })
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val key = factory.generateSecret(spec)
        return SecretKeySpec(key.encoded, "AES")
    }

    /** Encrypts with AES-GCM; returns base64(iv || ciphertext). */
    fun encrypt(key: SecretKeySpec, plaintext: String): String {
        val iv = ByteArray(IV_BYTES)
        SecureRandom().nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val out = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, out, 0, iv.size)
        System.arraycopy(encrypted, 0, out, iv.size, encrypted.size)
        return encode(out)
    }

    /** Decrypts base64(iv || ciphertext) produced by [encrypt]. Throws on wrong key. */
    fun decrypt(key: SecretKeySpec, payloadB64: String): String {
        val blob = decode(payloadB64)
        require(blob.size > IV_BYTES) { "Corrupted payload" }
        val iv = blob.copyOfRange(0, IV_BYTES)
        val body = blob.copyOfRange(IV_BYTES, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }

    /** The encrypted verifier stored alongside the salt; proves a passphrase. */
    fun makeVerifier(key: SecretKeySpec): String = encrypt(key, VERIFIER_PLAINTEXT)

    /** True when the passphrase + salt reproduce the stored verifier. */
    fun verifyPassphrase(passphrase: String, saltB64: String, verifierB64: String): Boolean =
        runCatching {
            val key = deriveKey(passphrase, saltB64)
            decrypt(key, verifierB64) == VERIFIER_PLAINTEXT
        }.getOrDefault(false)

    // --- Password generator (vault) ----------------------------------------

    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+[]{}<>?"

    /**
     * Strong, unambiguous password: at least one lower, one upper, one digit
     * and one symbol, filled randomly to [length], Fisher-Yates shuffled.
     */
    fun generatePassword(length: Int = 20, symbols: Boolean = true): String {
        val len = length.coerceIn(8, 64)
        val pools = mutableListOf(LOWER, UPPER, DIGITS)
        if (symbols) pools.add(SYMBOLS)
        val alphabet = pools.joinToString("")
        val random = SecureRandom()
        val chars = CharArray(len)
        pools.forEachIndexed { i, pool ->
            chars[i] = pool[random.nextInt(pool.length)]
        }
        for (i in pools.size until len) {
            chars[i] = alphabet[random.nextInt(alphabet.length)]
        }
        // Fisher-Yates shuffle with the SecureRandom.
        for (i in chars.indices.reversed()) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }

    // --- base64 helpers (URL of android.util.Base64 is replaced in tests) ----

    private fun encode(bytes: ByteArray): String =
        try {
            @Suppress("DEPRECATION")
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: NoClassDefFoundError) {
            java.util.Base64.getEncoder().encodeToString(bytes)
        }

    private fun decode(text: String): ByteArray =
        try {
            @Suppress("DEPRECATION")
            Base64.decode(text, Base64.NO_WRAP)
        } catch (_: NoClassDefFoundError) {
            java.util.Base64.getDecoder().decode(text)
        }
}
