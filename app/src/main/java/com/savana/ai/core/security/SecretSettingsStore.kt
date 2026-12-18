package com.savana.ai.core.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores provider credentials encrypted with an AES-256 key held by Android Keystore.
 *
 * The encrypted preferences are intentionally excluded from Android backup because
 * the Keystore key is device-bound and is not restored with app data.
 */
internal object SecretSettingsStore {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "savana.settings.aes.v1"
    private const val PREFS = "savana_secure_settings"
    private const val GEMINI = "gemini_api_key"
    private const val ELEVENLABS = "elevenlabs_api_key"
    private const val NVIDIA_NIM = "nvidia_nim_api_key"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    data class Keys(val gemini: String, val elevenLabs: String, val nvidiaNim: String = "")

    @Synchronized
    fun load(context: Context, legacy: SharedPreferences): Keys {
        val secure = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Keys(
            readOrMigrate(context, secure, legacy, GEMINI, "api_key"),
            readOrMigrate(context, secure, legacy, ELEVENLABS, "el_api_key"),
            readOrMigrate(context, secure, legacy, NVIDIA_NIM, "nvidia_nim_api_key")
        )
    }

    /**
     * Writes and verifies both credentials before deleting either legacy plaintext value.
     * Returns false on any encryption, persistence, or verification failure.
     */
    @Synchronized
    fun save(
        context: Context,
        legacy: SharedPreferences,
        gemini: String,
        elevenLabs: String,
        nvidiaNim: String = ""
    ): Boolean {
        return try {
            val secure = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val editor = secure.edit()
            if (gemini.isBlank()) editor.remove(GEMINI)
            else editor.putString(GEMINI, encrypt(getKey(), gemini))
            if (elevenLabs.isBlank()) editor.remove(ELEVENLABS)
            else editor.putString(ELEVENLABS, encrypt(getKey(), elevenLabs))
            if (nvidiaNim.isBlank()) editor.remove(NVIDIA_NIM)
            else editor.putString(NVIDIA_NIM, encrypt(getKey(), nvidiaNim))

            if (!editor.commit()) return false

            val geminiVerified = verify(secure, GEMINI, gemini)
            val elevenLabsVerified = verify(secure, ELEVENLABS, elevenLabs)
            val nvidiaVerified = verify(secure, NVIDIA_NIM, nvidiaNim)
            if (!geminiVerified || !elevenLabsVerified || !nvidiaVerified) return false

            // Only remove legacy values after both secure values have been verified.
            legacy.edit().remove("api_key").remove("el_api_key").commit()
        } catch (_: Exception) {
            false
        }
    }

    private fun readOrMigrate(
        context: Context,
        secure: SharedPreferences,
        legacy: SharedPreferences,
        secureName: String,
        legacyName: String
    ): String {
        if (secure.contains(secureName)) {
            try {
                val encoded = secure.getString(secureName, null) ?: return ""
                return decrypt(getKey(), encoded)
            } catch (_: Exception) {
                // Preserve any legacy copy if a secure value cannot be read.
                return legacy.getString(legacyName, "") ?: ""
            }
        }

        val oldValue = legacy.getString(legacyName, "") ?: ""
        if (oldValue.isBlank()) return oldValue

        return try {
            val encoded = encrypt(getKey(), oldValue)
            val stored = secure.edit().putString(secureName, encoded).commit()
            if (stored && verify(secure, secureName, oldValue)) {
                legacy.edit().remove(legacyName).commit()
                oldValue
            } else {
                oldValue
            }
        } catch (_: Exception) {
            oldValue
        }
    }

    private fun verify(prefs: SharedPreferences, name: String, expected: String): Boolean {
        if (expected.isBlank()) return !prefs.contains(name)
        val encoded = prefs.getString(name, null) ?: return false
        return decrypt(getKey(), encoded) == expected
    }

    private fun encrypt(key: SecretKey, plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val payload = ByteBuffer.allocate(cipher.iv.size + encrypted.size)
            .put(cipher.iv)
            .put(encrypted)
            .array()
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun decrypt(key: SecretKey, encoded: String): String {
        val payload = Base64.decode(encoded, Base64.NO_WRAP)
        require(payload.size > IV_BYTES) { "Encrypted credential payload is invalid" }
        val buffer = ByteBuffer.wrap(payload)
        val iv = ByteArray(IV_BYTES)
        buffer.get(iv)
        val encrypted = ByteArray(buffer.remaining())
        buffer.get(encrypted)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
    }

    private fun getKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
