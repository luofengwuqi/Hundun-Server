package com.hundun.server.android.browser

import java.net.HttpURLConnection
import java.net.URI
import javax.net.ssl.HttpsURLConnection

internal class FileBrowserLogin private constructor(
    private val action: URI,
    private val code: String,
) {
    val landingUrl: String = action.resolve("/").toASCIIString()

    fun redeem(mainOrigin: WebOrigin): String? {
        val payload = "code=$code".toByteArray(Charsets.US_ASCII)
        val connection = (action.toURL().openConnection() as HttpsURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 8_000
            instanceFollowRedirects = false
            useCaches = false
            doOutput = true
            setRequestProperty("Origin", mainOrigin.formatted)
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setFixedLengthStreamingMode(payload.size)
        }
        try {
            connection.outputStream.use { it.write(payload) }
            if (connection.responseCode != HttpURLConnection.HTTP_SEE_OTHER ||
                connection.getHeaderField("Location") != "/"
            ) return null
            val setCookies = connection.headerFields
                .filterKeys { it?.equals("Set-Cookie", ignoreCase = true) == true }
                .values
                .flatten()
            return parseSessionCookie(setCookies)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private val CODE = Regex("[A-Za-z0-9_-]{43}")
        private val SESSION_PAIR = Regex("__Host-HUNDUN_FILES=[A-Za-z0-9_-]{43}")

        fun parse(sitePolicy: SitePolicy, action: String, code: String): FileBrowserLogin? {
            if (!CODE.matches(code) || !sitePolicy.isAllowedExternalUrl(action)) return null
            val endpoint = URI(action)
            if (!endpoint.scheme.equals("https", ignoreCase = true) ||
                endpoint.rawPath != "/_hundun/sso" ||
                endpoint.rawQuery != null ||
                endpoint.rawFragment != null
            ) return null
            return FileBrowserLogin(endpoint, code)
        }

        internal fun parseSessionCookie(setCookieHeaders: List<String>): String? {
            val valid = setCookieHeaders.filter { raw ->
                if (raw.length > 512 || raw.any { it.isISOControl() }) return@filter false
                val parts = raw.split(';').map { it.trim() }
                val pair = parts.firstOrNull() ?: return@filter false
                if (!SESSION_PAIR.matches(pair)) return@filter false
                val attributes = parts.drop(1)
                val maxAge = attributes.firstOrNull { it.startsWith("Max-Age=", ignoreCase = true) }
                    ?.substringAfter('=')
                    ?.toLongOrNull()
                attributes.any { it.equals("Secure", ignoreCase = true) } &&
                    attributes.any { it.equals("HttpOnly", ignoreCase = true) } &&
                    attributes.any { it.equals("Path=/", ignoreCase = true) } &&
                    attributes.any { it.equals("SameSite=Strict", ignoreCase = true) } &&
                    attributes.none { it.startsWith("Domain=", ignoreCase = true) } &&
                    (maxAge == null || maxAge > 0)
            }
            return valid.singleOrNull()?.trim()
        }
    }
}
