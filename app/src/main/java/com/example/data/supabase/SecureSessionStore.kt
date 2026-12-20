package com.example.data.supabase

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.ui.theme.AppThemeMode
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts and stores the Supabase Auth session using Android Keystore AES-256-GCM.
 * Passwords and privileged service keys are never stored.
 * Theme preference is kept separately as a non-sensitive UI setting.
 */
class SecureSessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= IV_SIZE_BYTES) return null
        val iv = combined.copyOfRange(0, IV_SIZE_BYTES)
        val cipherText = combined.copyOfRange(IV_SIZE_BYTES, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }.getOrNull()

    fun saveSession(session: SupabaseSession) {
        val json = JSONObject().apply {
            put("accessToken", session.accessToken)
            put("refreshToken", session.refreshToken)
            put("expiresAtEpochSec", session.expiresAtEpochSec)
            put("userId", session.userId)
            put("email", session.email)
            put("fullName", session.fullName)
        }.toString()
        runCatching {
            prefs.edit().putString(KEY_SESSION, encrypt(json)).apply()
        }
    }

    fun loadSession(): SupabaseSession? {
        val encrypted = prefs.getString(KEY_SESSION, null) ?: return null
        val raw = decrypt(encrypted) ?: run {
            clearSession()
            return null
        }
        return runCatching {
            val o = JSONObject(raw)
            val access = o.optString("accessToken")
            val refresh = o.optString("refreshToken")
            val uid = o.optString("userId")
            if (access.isBlank() || uid.isBlank()) return null
            SupabaseSession(
                accessToken = access,
                refreshToken = refresh,
                expiresAtEpochSec = o.optLong("expiresAtEpochSec", 0L),
                userId = uid,
                email = o.optString("email"),
                fullName = o.optString("fullName"),
            )
        }.getOrNull()
    }

    fun clearSession() {
        prefs.edit().remove(KEY_SESSION).apply()
    }

    fun saveThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.storageKey).apply()
    }

    fun loadThemeMode(): AppThemeMode =
        AppThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.storageKey))

    companion object {
        private const val PREFS_NAME = "openkhata_secure_auth"
        private const val KEY_SESSION = "enc_session"
        private const val KEY_THEME_MODE = "ui_theme_mode"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "openkhata_session_aes256"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE_BYTES = 12
        private const val GCM_TAG_BITS = 128
    }
}
