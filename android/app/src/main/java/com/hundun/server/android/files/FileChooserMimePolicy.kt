package com.hundun.server.android.files

import java.util.Locale

object FileChooserMimePolicy {
    private val EXTENSION_MIME_TYPES = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "html" to "text/html",
        "htm" to "text/html",
        "pdf" to "application/pdf",
        "txt" to "text/plain",
    )

    fun mimeTypesForAccept(acceptTypes: Array<String>?): Array<String>? {
        if (acceptTypes.isNullOrEmpty()) return null
        val tokens = acceptTypes
            .flatMap { it.split(',', ' ') }
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        val result = linkedSetOf<String>()
        for (token in tokens) {
            when {
                token == "*/*" -> return null
                token.startsWith(".") -> {
                    val extension = token.removePrefix(".")
                    val mime = EXTENSION_MIME_TYPES[extension] ?: return null
                    result += mime
                }
                token.contains('/') -> {
                    if (!token.matches(Regex("^[a-z0-9.+-]+/[a-z0-9.+*-]+$"))) return null
                    result += token
                }
                else -> return null
            }
        }
        return result.takeIf { it.isNotEmpty() }?.toTypedArray()
    }
}
