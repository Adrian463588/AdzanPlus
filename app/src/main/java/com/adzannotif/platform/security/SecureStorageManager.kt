package com.adzannotif.platform.security

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Encrypted key-value storage manager backed by Android Keystore (AES-256 GCM).
 * Protects sensitive application data in private storage against offline physical extraction.
 */
@Singleton
@OptIn(ExperimentalEncodingApi::class)
class SecureStorageManager internal constructor(
    private val store: KeyValueStore,
    private val cipherVault: CipherVault,
) {
    interface KeyValueStore {
        fun getString(key: String): String?
        fun putString(key: String, value: String)
        fun remove(key: String)
        fun clear()
    }

    private class SharedPrefsKeyValueStore(
        private val prefs: SharedPreferences,
    ) : KeyValueStore {
        override fun getString(key: String): String? = prefs.getString(key, null)
        override fun putString(key: String, value: String) {
            prefs.edit().putString(key, value).apply()
        }
        override fun remove(key: String) {
            prefs.edit().remove(key).apply()
        }
        override fun clear() {
            prefs.edit().clear().apply()
        }
    }

    @Inject
    constructor(
        @ApplicationContext context: Context,
        keystoreHelper: KeystoreHelper,
    ) : this(
        store = SharedPrefsKeyValueStore(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        ),
        cipherVault = keystoreHelper,
    )

    companion object {
        private const val PREFS_NAME = "adzan_secure_vault"
        private const val KEY_ALIAS = "adzan_storage_master_key"
        private const val DELIMITER = ":"
    }

    /**
     * Encrypts and persists a string value.
     */
    @Synchronized
    fun putSecureString(key: String, value: String) {
        val (iv, ciphertext) = cipherVault.encrypt(KEY_ALIAS, value.toByteArray(Charsets.UTF_8))
        val ivBase64 = Base64.encode(iv)
        val cipherBase64 = Base64.encode(ciphertext)
        store.putString(key, "$ivBase64$DELIMITER$cipherBase64")
    }

    /**
     * Retrieves and decrypts a persisted string value, or null if absent or invalid.
     */
    @Synchronized
    fun getSecureString(key: String): String? {
        val raw = store.getString(key) ?: return null
        val parts = raw.split(DELIMITER)
        if (parts.size != 2) return null

        return try {
            val iv = Base64.decode(parts[0])
            val ciphertext = Base64.decode(parts[1])
            val decryptedBytes = cipherVault.decrypt(KEY_ALIAS, iv, ciphertext)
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
        store.remove(key)
    }

    /**
     * Clears all encrypted entries.
     */
    @Synchronized
    fun clearAll() {
        store.clear()
    }
}
