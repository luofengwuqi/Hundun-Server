package com.hundun.server.android.browser

import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.util.Locale

internal class ServiceSsoLogin private constructor(
    private val gateway: Gateway,
    private val action: URI,
    private val mainOrigin: WebOrigin,
    private val code: String,
) {
    val landingUrl: String = action.resolve("/").toASCIIString()

    fun redeem(): String? {
        val payload = "code=$code".toByteArray(Charsets.US_ASCII)
        val url = action.toURL()
        val connection = (if (gateway == Gateway.FILES_LAN) url.openConnection(Proxy.NO_PROXY)
            else url.openConnection()) as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.doOutput = true
            connection.setRequestProperty("Origin", mainOrigin.formatted)
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.setFixedLengthStreamingMode(payload.size)
            connection.outputStream.use { it.write(payload) }
            return sessionCookie(
                status = connection.responseCode,
                location = connection.getHeaderField("Location"),
                refresh = connection.getHeaderField("Refresh"),
                setCookies = connection.headerFields
                    .filterKeys { it?.equals("Set-Cookie", ignoreCase = true) == true }
                    .values.flatten(),
            )
        } finally {
            connection.disconnect()
        }
    }

    internal fun sessionCookie(status: Int, location: String?, refresh: String?, setCookies: List<String>): String? {
        val validLanding = if (gateway == Gateway.FILES_PUBLIC && mainOrigin.scheme == "https") {
            status == HttpURLConnection.HTTP_SEE_OTHER && location == "/" && refresh == null
        } else {
            status == HttpURLConnection.HTTP_OK && location == null &&
                refresh?.trim()?.equals("0; url=/", ignoreCase = true) == true
        }
        if (!validLanding) return null

        val raw = setCookies.singleOrNull { it.substringBefore(';').substringBefore('=').trim() == gateway.cookieName }
            ?: return null
        if (raw.length > 512 || raw.any { it.isISOControl() }) return null
        val parts = raw.split(';').map { it.trim() }
        val pair = parts.first()
        if (!pair.startsWith("${gateway.cookieName}=") || !HANDLE.matches(pair.substringAfter('='))) return null

        val attributes = parts.drop(1).map { attribute ->
            attribute.substringBefore('=').trim().lowercase(Locale.ROOT) to attribute.substringAfter('=', "").trim()
        }.toMap()
        if (attributes.size != parts.size - 1 || "domain" in attributes ||
            attributes["path"] != "/" || attributes["httponly"] != "" ||
            attributes["secure"] != (if (gateway.secure) "" else null) ||
            !gateway.sameSite.equals(attributes["samesite"], ignoreCase = true) ||
            (attributes["max-age"]?.toLongOrNull() ?: 0) <= 0
        ) return null
        return raw.trim()
    }

    private enum class Gateway(val cookieName: String, val secure: Boolean, val sameSite: String) {
        FILES_PUBLIC("__Host-HUNDUN_FILES", true, "Strict"),
        FILES_LAN("HUNDUN_FILES_LAN", false, "Lax"),
        MAGPIE("HUNDUN_MAGPIE", true, "Lax"),
    }

    companion object {
        private const val REDEEM_PATH = "/_hundun/sso"
        private val HANDLE = Regex("[A-Za-z0-9_-]{43}")
        private val FILES_PUBLIC_ORIGIN = WebOrigin("https", "files.hundun.fashion", 443)
        private val MAGPIE_ORIGIN = WebOrigin("https", "magpie.hundun.fashion", 443)

        fun parse(sitePolicy: SitePolicy, service: String, action: String, code: String): ServiceSsoLogin? {
            if (!HANDLE.matches(code)) return null
            val origin = sitePolicy.externalOrigin(action) ?: return null
            val endpoint = URI(action)
            if (endpoint.rawPath != REDEEM_PATH || endpoint.rawQuery != null || endpoint.rawFragment != null) return null
            val gateway = when {
                service == "F2" && origin == FILES_PUBLIC_ORIGIN -> Gateway.FILES_PUBLIC
                service == "F2" && sitePolicy.isLanFileGateway(origin) -> Gateway.FILES_LAN
                service == "A7" && origin == MAGPIE_ORIGIN && sitePolicy.mainOrigin.scheme == "https" -> Gateway.MAGPIE
                else -> return null
            }
            return ServiceSsoLogin(gateway, URI(origin.formatted + REDEEM_PATH), sitePolicy.mainOrigin, code)
        }
    }
}
