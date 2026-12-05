package com.adzannotif.platform.security

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SecureStorageManagerTest {

    private class InMemoryKeyValueStore : SecureStorageManager.KeyValueStore {
        private val map = mutableMapOf<String, String>()

        override fun getString(key: String): String? = map[key]
        override fun putString(key: String, value: String) {
            map[key] = value
        }
        override fun remove(key: String) {
            map.remove(key)
        }
        override fun clear() {
            map.clear()
        }
        fun rawGet(key: String): String? = map[key]
        fun rawPut(key: String, value: String) {
            map[key] = value
        }
    }

    private class FakeCipherVault : CipherVault {
        override fun encrypt(alias: String, plaintext: ByteArray): Pair<ByteArray, ByteArray> {
            val iv = byteArrayOf(1, 2, 3, 4)
            val cipher = StringObfuscator.obfuscate(String(plaintext, Charsets.UTF_8), 0x3C)
            return iv to cipher
        }

        override fun decrypt(alias: String, iv: ByteArray, ciphertext: ByteArray): ByteArray {
            if (!iv.contentEquals(byteArrayOf(1, 2, 3, 4))) {
                throw IllegalArgumentException("Invalid IV")
            }
            return StringObfuscator.deobfuscate(ciphertext, 0x3C).toByteArray(Charsets.UTF_8)
        }
    }

    @Test
    fun putAndGetSecureString_roundTripsEncryptedPayload() {
        val store = InMemoryKeyValueStore()
        val manager = SecureStorageManager(store, FakeCipherVault())

        manager.putSecureString("location_snapshot", "Yogyakarta:-7.79,110.36")

        val storedRaw = store.rawGet("location_snapshot")
        assertEquals(true, storedRaw?.contains(":") == true)
        assertEquals(false, storedRaw?.contains("Yogyakarta") == true)

        assertEquals("Yogyakarta:-7.79,110.36", manager.getSecureString("location_snapshot"))
    }

    @Test
    fun getSecureString_returnsNullOnCorruptedOrMissingEntries() {
        val store = InMemoryKeyValueStore()
        val manager = SecureStorageManager(store, FakeCipherVault())

        assertNull(manager.getSecureString("missing"))

        store.rawPut("bad_format", "no_delimiter")
        assertNull(manager.getSecureString("bad_format"))

        store.rawPut("bad_iv", "AAAA:BBBB")
        assertNull(manager.getSecureString("bad_iv"))
    }

    @Test
    fun removeAndClearAll_deletePersistedEntries() {
        val store = InMemoryKeyValueStore()
        val manager = SecureStorageManager(store, FakeCipherVault())

        manager.putSecureString("k1", "v1")
        manager.putSecureString("k2", "v2")
        manager.remove("k1")

        assertNull(manager.getSecureString("k1"))
        assertEquals("v2", manager.getSecureString("k2"))

        manager.clearAll()
        assertNull(manager.getSecureString("k2"))
    }
}
