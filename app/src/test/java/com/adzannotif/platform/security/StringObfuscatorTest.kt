package com.adzannotif.platform.security

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

class StringObfuscatorTest {

    @Test
    fun testBasicObfuscationAndDeobfuscation() {
        val original = "AdzanPlusSecretKey2026"
        val obfuscated = StringObfuscator.obfuscate(original)

        // Ensure obfuscated bytes do not match plaintext ASCII
        assertFalse(obfuscated.contentEquals(original.toByteArray(Charsets.UTF_8)))

        val restored = StringObfuscator.deobfuscate(obfuscated)
        assertEquals(original, restored)
    }

    @Test
    fun testUnicodeAndMultilingualStrings() {
        val complexString = "حي على الصلاة - Jadwal Sholat Terverifikasi"
        val obfuscated = StringObfuscator.obfuscate(complexString)
        val restored = StringObfuscator.deobfuscate(obfuscated)

        assertEquals(complexString, restored)
    }

    @Test
    fun testEmptyString() {
        val empty = ""
        val obfuscated = StringObfuscator.obfuscate(empty)
        assertEquals(0, obfuscated.size)

        val restored = StringObfuscator.deobfuscate(obfuscated)
        assertEquals(empty, restored)
    }

    @Test
    fun testCustomKeyDiversity() {
        val message = "SensitiveFormulaConstants"
        val keyA: Byte = 0x1F
        val keyB: Byte = 0x7E

        val obfuscatedA = StringObfuscator.obfuscate(message, keyA)
        val obfuscatedB = StringObfuscator.obfuscate(message, keyB)

        assertNotEquals(obfuscatedA.toList(), obfuscatedB.toList())
        assertEquals(message, StringObfuscator.deobfuscate(obfuscatedA, keyA))
        assertEquals(message, StringObfuscator.deobfuscate(obfuscatedB, keyB))
    }
}
