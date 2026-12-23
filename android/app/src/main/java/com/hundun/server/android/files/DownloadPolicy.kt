package com.hundun.server.android.files

import java.net.URLDecoder
import java.nio.charset.Charset

object DownloadPolicy {
    private const val MAX_FILENAME_LENGTH = 120
    private const val INVALID_FILENAME_CHARS = "<>:|?*"

    fun sanitizeFileName(raw: String?, fallback: String = "download"): String {
        val base = raw.orEmpty()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .map { character ->
                when {
                    character.isWhitespace() -> ' '
                    character.isISOControl() || character in INVALID_FILENAME_CHARS -> '_'
                    else -> character
                }
            }
            .joinToString("")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
        if (base.isBlank() || base == "." || base == "..") return fallback
        if (base.length <= MAX_FILENAME_LENGTH) return base
        val lastDot = base.lastIndexOf('.')
        val extension = if (lastDot > 0 && base.length - lastDot <= 15) base.substring(lastDot) else ""
        return base.substring(0, MAX_FILENAME_LENGTH - extension.length) + extension
    }

    fun parseContentDispositionFileName(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val cleanHeader = header.substringBefore('\r').substringBefore('\n')
        val segments = splitParameters(cleanHeader)
        var plainName: String? = null
        for (segment in segments.drop(1)) {
            val separator = segment.indexOf('=')
            if (separator <= 0) continue
            val key = segment.substring(0, separator).trim().lowercase()
            var value = segment.substring(separator + 1).trim()
            if (key == "filename*") {
                val decoded = decodeExtendedValue(value)
                if (decoded != null) {
                    val sanitized = sanitizeFileName(decoded, fallback = "")
                    if (sanitized.isNotEmpty()) return sanitized
                }
            } else if (key == "filename") {
                if (value.startsWith("\"") && value.endsWith("\"") && value.length >= 2) {
                    value = value.substring(1, value.length - 1)
                        .replace("\\\"", "\"")
                        .replace("\\\\", "\\")
                }
                val sanitized = sanitizeFileName(value, fallback = "")
                if (sanitized.isNotEmpty()) plainName = sanitized
            }
        }
        return plainName
    }

    private fun splitParameters(header: String): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var escaped = false
        for (character in header) {
            when {
                escaped -> {
                    current.append(character)
                    escaped = false
                }
                character == '\\' && inQuotes -> {
                    current.append(character)
                    escaped = true
                }
                character == '"' -> {
                    inQuotes = !inQuotes
                    current.append(character)
                }
                character == ';' && !inQuotes -> {
                    parts += current.toString()
                    current.setLength(0)
                }
                else -> current.append(character)
            }
        }
        parts += current.toString()
        return parts
    }

    private fun decodeExtendedValue(rawValue: String): String? {
        val value = rawValue.trim().trim('"')
        val firstQuote = value.indexOf('\'')
        val secondQuote = if (firstQuote >= 0) value.indexOf('\'', firstQuote + 1) else -1
        if (firstQuote <= 0 || secondQuote <= firstQuote) return null
        val charsetName = value.substring(0, firstQuote).trim()
        val encoded = value.substring(secondQuote + 1)
        val charset = try {
            Charset.forName(charsetName)
        } catch (_: Exception) {
            return null
        }
        return try {
            URLDecoder.decode(encoded.replace("+", "%2B"), charset.name())
        } catch (_: Exception) {
            null
        }
    }
}
