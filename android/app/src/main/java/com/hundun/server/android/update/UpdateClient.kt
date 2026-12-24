package com.hundun.server.android.update

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets

sealed interface UpdateCheckResult {
    data object NoRelease : UpdateCheckResult
    data class Available(val download: UpdateDownload) : UpdateCheckResult
    data object Failed : UpdateCheckResult
}

class UpdateClient(
    private val userAgent: String,
) {
    fun check(): UpdateCheckResult {
        val providers = UpdateProvider.entries
        val outcomes = arrayOfNulls<ProviderOutcome>(providers.size)
        val threads = providers.map { provider ->
            Thread({
                outcomes[provider.ordinal] = try {
                    checkProvider(provider)
                } catch (_: Exception) {
                    ProviderOutcome.Failed
                }
            }, "hundun-update-${provider.name.lowercase()}").apply {
                isDaemon = true
                start()
            }
        }
        val deadline = System.currentTimeMillis() + CHECK_TIMEOUT_MS
        for (thread in threads) {
            val remaining = deadline - System.currentTimeMillis()
            if (remaining > 0) {
                runCatching { thread.join(remaining) }
            }
            if (thread.isAlive) thread.interrupt()
        }
        val resolved = outcomes.filterNotNull()
        val candidates = resolved.mapNotNull { (it as? ProviderOutcome.Success)?.download }
        if (candidates.isNotEmpty()) {
            return UpdateCheckResult.Available(candidates.maxBy { it.manifest.versionCode })
        }
        return if (resolved.any { it is ProviderOutcome.Success }) {
            UpdateCheckResult.NoRelease
        } else {
            UpdateCheckResult.Failed
        }
    }

    private fun checkProvider(provider: UpdateProvider): ProviderOutcome {
        val body = getText(provider, releaseListUrl(provider), MAX_RELEASE_LIST_BYTES)
            ?: return ProviderOutcome.Failed
        val entries = ReleaseListParser.parse(provider, body)
            ?: return ProviderOutcome.Failed
        if (entries.isEmpty()) return ProviderOutcome.Success(null)
        for (entry in entries.take(MAX_MANIFEST_ATTEMPTS)) {
            val manifestBody = getFollowingRedirects(
                provider = provider,
                rawUrl = entry.manifestUrl,
                limit = MAX_MANIFEST_BYTES,
            ) ?: continue
            val parsed = UpdateManifestParser.parse(manifestBody, entry.versionName)
            if (parsed is UpdateParseResult.Release) {
                return ProviderOutcome.Success(
                    UpdateDownload(
                        provider = provider,
                        manifest = parsed.manifest,
                        apkUrl = entry.apkUrl,
                    ),
                )
            }
        }
        return ProviderOutcome.Failed
    }

    private fun releaseListUrl(provider: UpdateProvider): String {
        return when (provider) {
            UpdateProvider.GITHUB ->
                "https://api.github.com/repos/$REPOSITORY/releases?per_page=$MAX_RELEASES"
            UpdateProvider.GITEE ->
                "https://gitee.com/api/v5/repos/$REPOSITORY/releases?per_page=$MAX_RELEASES"
        }
    }

    private fun getFollowingRedirects(
        provider: UpdateProvider,
        rawUrl: String,
        limit: Int,
    ): String? {
        var target = runCatching { URI(rawUrl) }.getOrNull() ?: return null
        if (!UpdateDownloadPolicy.isAllowedUrl(provider, rawUrl)) return null
        repeat(UpdateDownloadPolicy.MAX_REDIRECTS + 1) {
            var connection: HttpURLConnection? = null
            try {
                connection = open(provider, target, "application/json")
                val status = connection.responseCode
                if (status == HttpURLConnection.HTTP_OK) {
                    return readBoundedText(connection, limit)
                }
                if (status !in REDIRECT_STATUSES) return null
                val next = UpdateDownloadPolicy.resolveRedirect(
                    provider,
                    target,
                    connection.getHeaderField("Location"),
                ) ?: return null
                target = next
            } catch (_: Exception) {
                return null
            } finally {
                connection?.disconnect()
            }
        }
        return null
    }

    private fun getText(provider: UpdateProvider, rawUrl: String, limit: Int): String? {
        if (!UpdateDownloadPolicy.isAllowedUrl(provider, rawUrl)) return null
        val target = runCatching { URI(rawUrl) }.getOrNull() ?: return null
        var connection: HttpURLConnection? = null
        return try {
            connection = open(provider, target, "application/json")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val contentType = connection.contentType.orEmpty()
            if (contentType.isNotBlank() &&
                !contentType.startsWith("application/json", ignoreCase = true)
            ) return null
            readBoundedText(connection, limit)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun open(provider: UpdateProvider, target: URI, accept: String): HttpURLConnection {
        return (URL(target.toASCIIString()).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = false
            useCaches = false
            setRequestProperty("Accept", accept)
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("Cache-Control", "no-store")
            setRequestProperty("User-Agent", userAgent)
            if (provider == UpdateProvider.GITHUB) {
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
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

    private sealed interface ProviderOutcome {
        data class Success(val download: UpdateDownload?) : ProviderOutcome
        data object Failed : ProviderOutcome
    }

    companion object {
        private const val REPOSITORY = "luofengwuqi/Hundun-Server"
        private const val CONNECT_TIMEOUT_MS = 6_000
        private const val READ_TIMEOUT_MS = 8_000
        private const val CHECK_TIMEOUT_MS = 25_000L
        private const val MAX_RELEASES = 10
        private const val MAX_MANIFEST_ATTEMPTS = 3
        private const val MAX_RELEASE_LIST_BYTES = 512 * 1024
        private const val MAX_MANIFEST_BYTES = 16 * 1024
        private val REDIRECT_STATUSES = setOf(301, 302, 303, 307, 308)
    }
}
