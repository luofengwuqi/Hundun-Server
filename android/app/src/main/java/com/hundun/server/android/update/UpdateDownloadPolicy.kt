package com.hundun.server.android.update

import java.net.URI
import java.util.Locale

object UpdateDownloadPolicy {
    const val MAX_REDIRECTS = 5
    private const val MAX_URL_LENGTH = 4096

    fun isAllowedUrl(provider: UpdateProvider, rawUrl: String): Boolean {
        val uri = parseHttpsUrl(rawUrl) ?: return false
        val host = uri.host.lowercase(Locale.ROOT).trimEnd('.')
        if (uri.port != -1 && uri.port != 443) return false
        return when (provider) {
            UpdateProvider.GITHUB -> host == "github.com" ||
                host == "api.github.com" ||
                host.endsWith(".githubusercontent.com")
            UpdateProvider.GITEE -> host == "gitee.com" || host.endsWith(".gitee.com")
        }
    }

    fun resolveRedirect(provider: UpdateProvider, current: URI, location: String?): URI? {
        if (location.isNullOrBlank() || location.length > MAX_URL_LENGTH) return null
        val resolved = runCatching { current.resolve(location) }.getOrNull() ?: return null
        if (!isAllowedUrl(provider, resolved.toASCIIString())) return null
        return resolved
    }

    private fun parseHttpsUrl(rawUrl: String): URI? {
        if (rawUrl.isBlank() || rawUrl.length > MAX_URL_LENGTH) return null
        if (rawUrl.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return null
        if (uri.isOpaque || uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) return null
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) return null
        return uri
    }
}
