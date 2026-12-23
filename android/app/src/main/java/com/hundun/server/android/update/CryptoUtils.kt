package com.hundun.server.android.update

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

internal object CryptoUtils {
    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val output = CharArray(digest.size * 2)
        digest.forEachIndexed { index, byte ->
            val value = byte.toInt() and 0xFF
            output[index * 2] = HEX_CHARS[value ushr 4]
            output[index * 2 + 1] = HEX_CHARS[value and 0x0F]
        }
        return String(output)
    }

    fun hexEquals(expected: String, actual: String): Boolean {
        return MessageDigest.isEqual(
            expected.toByteArray(StandardCharsets.US_ASCII),
            actual.toByteArray(StandardCharsets.US_ASCII),
        )
    }
}
