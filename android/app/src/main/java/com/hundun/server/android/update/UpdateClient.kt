package com.hundun.server.android.update

import com.hundun.server.android.browser.SitePolicy
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

sealed interface UpdateCheckResult {
    data object NoRelease : UpdateCheckResult
    data class Available(val manifest: UpdateManifest) : UpdateCheckResult
    data object Failed : UpdateCheckResult
}

class UpdateClient(
    private val sitePolicy: SitePolicy,
    private val userAgent: String,
) {
    fun check(): UpdateCheckResult {
        val updateUrl = sitePolicy.resolveSitePath("/api/app/update")
            ?: return UpdateCheckResult.Failed
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(updateUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-store")
                setRequestProperty("User-Agent", userAgent)
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return UpdateCheckResult.Failed
            }
            val contentType = connection.contentType.orEmpty()
            if (contentType.isNotBlank() &&
                !contentType.startsWith("application/json", ignoreCase = true)
            ) {
                return UpdateCheckResult.Failed
            }
            val body = readBoundedText(connection, MAX_RESPONSE_BYTES)
                ?: return UpdateCheckResult.Failed
            when (val parsed = UpdateManifestParser.parse(body)) {
                UpdateParseResult.NoRelease -> UpdateCheckResult.NoRelease
                is UpdateParseResult.Release -> UpdateCheckResult.Available(parsed.manifest)
                UpdateParseResult.Invalid -> UpdateCheckResult.Failed
            }
        } catch (_: Exception) {
            UpdateCheckResult.Failed
        } finally {
            connection?.disconnect()
        }
    }

    private fun readBoundedText(connection: HttpURLConnection, limit: Int): String? {
        val declaredLength = connection.contentLengthLong
        if (declaredLength > limit) return null
        connection.inputStream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > limit) return null
                output.write(buffer, 0, read)
            }
            return output.toString(StandardCharsets.UTF_8.name())
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MAX_RESPONSE_BYTES = 64 * 1024
    }
}
