package com.example.auth

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts and stores remembered login credentials per role (User vs Administrator)
 * using Android Keystore AES-GCM on device, with a deterministic AES-GCM fallback
 * when AndroidKeyStore is unavailable (e.g., local Robolectric JVM tests).
 */
internal class SavedCredentialVault(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun saveCredentials(roleKey: String, email: String, password: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty()) return
        val payload = JSONObject().apply {
            put("e", cleanEmail)
            put("p", password)
        }.toString()

        val encoded = runCatching { encryptPayload(payload) }.getOrNull() ?: return
        prefs.edit { putString("$KEY_PREFIX$roleKey", encoded) }
    }

    fun loadCredentials(roleKey: String): Pair<String, String>? {
        val encoded = try {
            prefs.getString("$KEY_PREFIX$roleKey", null)
        } catch (_: ClassCastException) {
            null
        } ?: return null

        val plain = runCatching { decryptPayload(encoded) }.getOrNull()
        if (plain == null) {
            clearCredentials(roleKey)
            return null
        }
        return runCatching {
            val obj = JSONObject(plain)
            val email = obj.optString("e", "")
            val password = obj.optString("p", "")
            if (email.isBlank()) null else email to password
        }.getOrNull()
    }

    fun clearCredentials(roleKey: String) {
        prefs.edit { remove("$KEY_PREFIX$roleKey") }
    }

    private fun encryptPayload(plainText: String): String {
        val (key, isKeystoreBacked) = getOrCreateSecretKey()
            ?: throw IllegalStateException("Secure keystore unavailable")
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        if (isKeystoreBacked) {
            cipher.init(Cipher.ENCRYPT_MODE, key)
        } else {
            val iv = ByteArray(GCM_IV_LENGTH).also { SecureRandom().nextBytes(it) }
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val cipherB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ivB64:$cipherB64"
    }

    private fun decryptPayload(encoded: String): String? {
        val parts = encoded.split(":", limit = 2)
        if (parts.size != 2) return null
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
        val (key, _) = getOrCreateSecretKey() ?: return null
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, Charsets.UTF_8)
    }

    private fun isRobolectricTestRuntime(): Boolean {
        return Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
            Build.HARDWARE.equals("robolectric", ignoreCase = true)
    }

    private fun getOrCreateSecretKey(): Pair<SecretKey, Boolean>? {
        val keystoreKey = runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) {
                existing
            } else {
                val keyGen = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    ANDROID_KEYSTORE
                )
                val spec = KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGen.init(spec)
                keyGen.generateKey()
            }
        }.getOrNull()
        if (keystoreKey != null) return keystoreKey to true
        return if (isRobolectricTestRuntime()) {
            getOrCreateFallbackKey() to false
        } else {
            null
        }
    }

    private fun getOrCreateFallbackKey(): SecretKey {
        val existingSaltB64 = try {
            prefs.getString(KEY_FALLBACK_WRAP, null)
        } catch (_: ClassCastException) {
            null
        }
        val saltBytes = if (!existingSaltB64.isNullOrBlank()) {
            runCatching { Base64.decode(existingSaltB64, Base64.NO_WRAP) }.getOrNull()
        } else {
            null
        } ?: ByteArray(32).also { generated ->
            SecureRandom().nextBytes(generated)
            prefs.edit {
                putString(KEY_FALLBACK_WRAP, Base64.encodeToString(generated, Base64.NO_WRAP))
            }
        }
        val binding = "${context.packageName}:${Build.FINGERPRINT}:${Build.MODEL}".toByteArray(Charsets.UTF_8)
        val derivedKey = MessageDigest.getInstance("SHA-256").digest(saltBytes + binding)
        return SecretKeySpec(derivedKey, "AES")
    }

    companion object {
        private const val PREF_NAME = "app_saved_credentials_vault"
        private const val KEY_PREFIX = "cred_v1_"
        private const val KEY_FALLBACK_WRAP = "vault_local_salt"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "charfeddine_saved_login_aes_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128

        const val ROLE_USER = "user"
        const val ROLE_ADMIN = "admin"
    }
}
