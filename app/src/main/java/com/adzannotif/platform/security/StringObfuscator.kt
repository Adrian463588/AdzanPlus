package com.adzannotif.platform.security

/**
 * Utility for masking and unmasking sensitive constant strings, formulas, and keys
 * to prevent plaintext string extraction via decompiler (JADX, APKTool, strings binary).
 * Pure Kotlin, zero Android dependencies.
 */
object StringObfuscator {

    private const val DEFAULT_MASK_KEY: Byte = 0x5A

    /**
     * Obfuscates a plaintext string into a masked byte array using rotating XOR.
     */
    fun obfuscate(input: String, key: Byte = DEFAULT_MASK_KEY): ByteArray {
        val bytes = input.toByteArray(Charsets.UTF_8)
        val masked = ByteArray(bytes.size)
        for (i in bytes.indices) {
            val rotatingKey = (key.toInt() xor (i and 0xFF)).toByte()
            masked[i] = (bytes[i].toInt() xor rotatingKey.toInt()).toByte()
        }
        return masked
    }

    /**
     * Deobfuscates a masked byte array back into the original string.
     */
    fun deobfuscate(masked: ByteArray, key: Byte = DEFAULT_MASK_KEY): String {
        val unmasked = ByteArray(masked.size)
        for (i in masked.indices) {
            val rotatingKey = (key.toInt() xor (i and 0xFF)).toByte()
            unmasked[i] = (masked[i].toInt() xor rotatingKey.toInt()).toByte()
        }
        return String(unmasked, Charsets.UTF_8)
    }
}
