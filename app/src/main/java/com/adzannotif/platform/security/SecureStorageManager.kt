package com.adzannotif.platform.security

import android.content.Context
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Encrypted key-value storage manager backed by Android Keystore (AES-256 GCM).
 * Protects sensitive application data in private storage against offline physical extraction.
 */
@Singleton
class SecureStorageManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val keystoreHelper: KeystoreHelper,
) {
    companion object {
        private const val PREFS_NAME = "adzan_secure_vault"
        private const val KEY_ALIAS = "adzan_storage_master_key"
        private const val DELIMITER = ":"
    }

    private val sharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Encrypts and persists a string value.
     */
    @Synchronized
    fun putSecureString(key: String, value: String) {
        val (iv, ciphertext) = keystoreHelper.encrypt(KEY_ALIAS, value.toByteArray(Charsets.UTF_8))
        val ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val cipherBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        val combined = "$ivBase64$DELIMITER$cipherBase64"

        sharedPreferences.edit()
            .putString(key, combined)
            .apply()
    }

    /**
     * Retrieves and decrypts a persisted string value, or null if absent or invalid.
     */
    @Synchronized
    fun getSecureString(key: String): String? {
        val raw = sharedPreferences.getString(key, null) ?: return null
        val parts = raw.split(DELIMITER)
        if (parts.size != 2) return null

        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val decryptedBytes = keystoreHelper.decrypt(KEY_ALIAS, iv, ciphertext)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Removes a stored entry.
     */
    @Synchronized
    fun remove(key: String) {
        sharedPreferences.edit().remove(key).apply()
    }

    /**
     * Clears all encrypted entries.
     */
    @Synchronized
    fun clearAll() {
        sharedPreferences.edit().clear().apply()
    }
}
