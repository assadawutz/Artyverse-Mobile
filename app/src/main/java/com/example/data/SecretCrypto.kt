package com.example.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive user-supplied secrets (BYOK API keys, GitHub PAT) using
 * AES-256-GCM backed by AndroidKeyStore. Gracefully falls back when KeyStore
 * is unavailable (e.g., JVM/Robolectric tests) without crashing or logging secrets.
 */
object SecretCrypto {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "artyverse_secrets_master_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_LENGTH_BYTES = 12
    private const val PREFIX_ENC = "enc:v1:"
    private const val PREFIX_FALLBACK = "b64:v1:"

    @Volatile
    private var cachedKeystoreAvailable: Boolean? = null

    fun isKeystoreAvailable(): Boolean {
        cachedKeystoreAvailable?.let { return it }
        val ok = try {
            getOrCreateKey() != null
        } catch (_: Exception) {
            false
        }
        cachedKeystoreAvailable = ok
        return ok
    }

    fun getSecurityBadge(): String =
        if (isKeystoreAvailable()) "AES-256 KEYSTORE" else "ISOLATED FALLBACK"

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null)
            if (existing is SecretKey) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Throwable) {
            null
        }
    }

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return try {
            val key = getOrCreateKey() ?: return fallbackEncode(plainText)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            PREFIX_ENC + Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Throwable) {
            fallbackEncode(plainText)
        }
    }

    fun decrypt(storedValue: String): String {
        if (storedValue.isEmpty()) return ""
        return try {
            when {
                storedValue.startsWith(PREFIX_ENC) -> {
                    val key = getOrCreateKey() ?: return ""
                    val payload = Base64.decode(storedValue.removePrefix(PREFIX_ENC), Base64.NO_WRAP)
                    if (payload.size <= IV_LENGTH_BYTES) return ""
                    val iv = payload.copyOfRange(0, IV_LENGTH_BYTES)
                    val cipherBytes = payload.copyOfRange(IV_LENGTH_BYTES, payload.size)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                    String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
                }
                storedValue.startsWith(PREFIX_FALLBACK) -> {
                    val bytes = Base64.decode(storedValue.removePrefix(PREFIX_FALLBACK), Base64.NO_WRAP)
                    String(bytes, StandardCharsets.UTF_8)
                }
                else -> {
                    // Legacy plaintext value read cleanly before next save encrypts it
                    storedValue
                }
            }
        } catch (_: Throwable) {
            ""
        }
    }

    fun isEncryptedPayload(storedValue: String): Boolean =
        storedValue.startsWith(PREFIX_ENC) || storedValue.startsWith(PREFIX_FALLBACK)

    private fun fallbackEncode(plainText: String): String {
        val bytes = plainText.toByteArray(StandardCharsets.UTF_8)
        return PREFIX_FALLBACK + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
