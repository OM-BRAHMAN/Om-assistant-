package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val TAG = "ApiKeyVault"
private const val KEY_ALIAS = "om_jarvis_gemini_key_aes"
private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val TRANSFORMATION = "AES/GCM/NoPadding"

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "om_secure_vault")

class ApiKeyVault(private val context: Context) {

    private object Keys {
        val ENCRYPTED_GEMINI_KEY = stringPreferencesKey("enc_gemini_api_key")
        val KEY_MODE_PREFIX = stringPreferencesKey("enc_mode")
        val ENCRYPTED_ELEVENLABS_KEY = stringPreferencesKey("enc_elevenlabs_api_key")
        val ELEVENLABS_MODE_PREFIX = stringPreferencesKey("enc_elevenlabs_mode")
    }

    val hasCustomKeyFlow: Flow<Boolean> = context.vaultDataStore.data.map { prefs ->
        !prefs[Keys.ENCRYPTED_GEMINI_KEY].isNullOrBlank()
    }

    val maskedKeyFlow: Flow<String> = context.vaultDataStore.data.map { prefs ->
        val raw = decryptStoredValue(
            cipherPayload = prefs[Keys.ENCRYPTED_GEMINI_KEY],
            mode = prefs[Keys.KEY_MODE_PREFIX]
        )
        maskKey(raw)
    }

    val hasElevenLabsKeyFlow: Flow<Boolean> = context.vaultDataStore.data.map { prefs ->
        val hasVault = !prefs[Keys.ENCRYPTED_ELEVENLABS_KEY].isNullOrBlank()
        hasVault || !buildConfigElevenLabsKeyOrNull().isNullOrBlank()
    }

    val maskedElevenLabsKeyFlow: Flow<String> = context.vaultDataStore.data.map { prefs ->
        val vaultRaw = decryptStoredValue(
            cipherPayload = prefs[Keys.ENCRYPTED_ELEVENLABS_KEY],
            mode = prefs[Keys.ELEVENLABS_MODE_PREFIX]
        )?.trim()?.takeIf { it.isNotEmpty() }
        val effective = vaultRaw ?: buildConfigElevenLabsKeyOrNull()
        maskKey(effective)
    }

    suspend fun getApiKey(): String? {
        val prefs = context.vaultDataStore.data.first()
        val decrypted = decryptStoredValue(
            cipherPayload = prefs[Keys.ENCRYPTED_GEMINI_KEY],
            mode = prefs[Keys.KEY_MODE_PREFIX]
        )
        return decrypted?.trim()?.takeIf { it.isNotEmpty() }
    }

    suspend fun saveApiKey(rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            clearApiKey()
            return
        }
        val (mode, encoded) = encryptValue(clean)
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.KEY_MODE_PREFIX] = mode
            prefs[Keys.ENCRYPTED_GEMINI_KEY] = encoded
        }
    }

    suspend fun clearApiKey() {
        context.vaultDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_GEMINI_KEY)
            prefs.remove(Keys.KEY_MODE_PREFIX)
        }
    }

    suspend fun getElevenLabsApiKey(): String? {
        val prefs = context.vaultDataStore.data.first()
        val vaultKey = decryptStoredValue(
            cipherPayload = prefs[Keys.ENCRYPTED_ELEVENLABS_KEY],
            mode = prefs[Keys.ELEVENLABS_MODE_PREFIX]
        )?.trim()?.takeIf { it.isNotEmpty() }
        return vaultKey ?: buildConfigElevenLabsKeyOrNull()
    }

    suspend fun hasVaultStoredElevenLabsKey(): Boolean {
        val prefs = context.vaultDataStore.data.first()
        return !prefs[Keys.ENCRYPTED_ELEVENLABS_KEY].isNullOrBlank()
    }

    suspend fun saveElevenLabsApiKey(rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            clearElevenLabsApiKey()
            return
        }
        val (mode, encoded) = encryptValue(clean)
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.ELEVENLABS_MODE_PREFIX] = mode
            prefs[Keys.ENCRYPTED_ELEVENLABS_KEY] = encoded
        }
    }

    suspend fun clearElevenLabsApiKey() {
        context.vaultDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_ELEVENLABS_KEY)
            prefs.remove(Keys.ELEVENLABS_MODE_PREFIX)
        }
    }

    private fun encryptValue(plainText: String): Pair<String, String> {
        return try {
            val secretKey = getOrCreateAesKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(1 + iv.size + cipherBytes.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
            "KEYSTORE_GCM" to Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (e: Exception) {
            // Robolectric / environments without KeyStore provider fallback
            Log.w(TAG, "AndroidKeyStore unavailable, using private app vault encoding: ${e.message}")
            val bytes = plainText.toByteArray(StandardCharsets.UTF_8)
            "OBFUSCATED_APP_PRIVATE" to Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    }

    private fun decryptStoredValue(cipherPayload: String?, mode: String?): String? {
        if (cipherPayload.isNullOrBlank()) return null
        return try {
            val rawBytes = Base64.decode(cipherPayload, Base64.NO_WRAP)
            if (mode == "KEYSTORE_GCM") {
                val ivLen = rawBytes[0].toInt() and 0xFF
                val iv = rawBytes.copyOfRange(1, 1 + ivLen)
                val encrypted = rawBytes.copyOfRange(1 + ivLen, rawBytes.size)
                val secretKey = getOrCreateAesKey()
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
                String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
            } else {
                String(rawBytes, StandardCharsets.UTF_8)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt stored API key", e)
            null
        }
    }

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val ELEVENLABS_PLACEHOLDER = "ELEVENLABS_API_KEY_DEFAULT_VALUE"

        fun buildConfigElevenLabsKeyOrNull(): String? {
            val raw = runCatching { BuildConfig.ELEVENLABS_API_KEY }.getOrNull()?.trim().orEmpty()
            if (raw.isBlank() || raw == ELEVENLABS_PLACEHOLDER || raw.startsWith("YOUR_")) {
                return null
            }
            return raw
        }

        fun maskKey(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            val trimmed = raw.trim()
            if (trimmed.length <= 8) return "•".repeat(trimmed.length)
            return "${trimmed.take(4)}${"•".repeat((trimmed.length - 8).coerceIn(4, 16))}${trimmed.takeLast(4)}"
        }
    }
}
