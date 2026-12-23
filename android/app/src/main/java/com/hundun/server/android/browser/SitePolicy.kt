package com.hundun.server.android.browser

import java.net.URI
import java.util.Locale

data class WebOrigin(
    val scheme: String,
    val host: String,
    val port: Int,
) {
    val authority: String
        get() = if ((scheme == "https" && port == 443) || (scheme == "http" && port == 80)) {
            host
        } else {
            "$host:$port"
        }

    val formatted: String
        get() = "$scheme://$authority"
}

sealed interface MainNavigationDecision {
    data object Allow : MainNavigationDecision
    data class OpenExternal(val url: String) : MainNavigationDecision
    data object Block : MainNavigationDecision
}

sealed interface ExternalNavigationDecision {
    data object Allow : ExternalNavigationDecision
    data object Block : ExternalNavigationDecision
}

class SitePolicy private constructor(
    val siteOrigin: String,
    val mainOrigin: WebOrigin,
    private val allowLocalHttp: Boolean,
) {
    val siteHomeUrl: String
        get() = siteOrigin

    val displayHost: String
        get() = mainOrigin.authority

    fun routeFromMain(rawUrl: String): MainNavigationDecision {
        val uri = parseAllowedWebUri(rawUrl) ?: return MainNavigationDecision.Block
        val origin = originOf(uri) ?: return MainNavigationDecision.Block
        return if (origin == mainOrigin) {
            MainNavigationDecision.Allow
        } else {
            MainNavigationDecision.OpenExternal(uri.toASCIIString())
        }
    }

    fun routeFromExternal(rawUrl: String): ExternalNavigationDecision {
        val uri = parseAllowedWebUri(rawUrl) ?: return ExternalNavigationDecision.Block
        val origin = originOf(uri) ?: return ExternalNavigationDecision.Block
        return if (origin != mainOrigin) {
            ExternalNavigationDecision.Allow
        } else {
            ExternalNavigationDecision.Block
        }
    }

    fun isMainOrigin(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = parseAllowedWebUri(rawUrl) ?: return false
        return originOf(uri) == mainOrigin
    }

    fun isAllowedExternalUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = parseAllowedWebUri(rawUrl) ?: return false
        val origin = originOf(uri) ?: return false
        return origin != mainOrigin
    }

    fun isMainRootUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = parseAllowedWebUri(rawUrl) ?: return false
        if (originOf(uri) != mainOrigin) return false
        return uri.rawPath.isNullOrEmpty() || uri.rawPath == "/"
    }

    fun isDownloadAllowed(rawUrl: String, fromMainWebView: Boolean): Boolean {
        val uri = parseAllowedWebUri(rawUrl) ?: return false
        val origin = originOf(uri) ?: return false
        return if (fromMainWebView) origin == mainOrigin else origin != mainOrigin
    }

    fun resolveDownloadRedirect(current: URI, location: String): URI? {
        if (location.isBlank()) return null
        val resolved = runCatching { current.resolve(location) }.getOrNull() ?: return null
        val target = parseAllowedWebUri(resolved.toASCIIString()) ?: return null
        return target.takeIf { originOf(it) == originOf(current) }
    }

    fun displayHostFor(rawUrl: String?, fallback: String = displayHost): String {
        if (rawUrl.isNullOrBlank()) return fallback
        val uri = parseAllowedWebUri(rawUrl) ?: return fallback
        return originOf(uri)?.authority ?: fallback
    }

    fun resolveSitePath(path: String): String? {
        if (!path.startsWith("/") || path.startsWith("//")) return null
        if (path.length > MAX_URL_LENGTH) return null
        if (path.any { it.isWhitespace() || it.isISOControl() || it == '\\' || it == '?' || it == '#' }) {
            return null
        }
        if (path.split('/').any { it == "." || it == ".." }) return null
        return siteOrigin.trimEnd('/') + path
    }

    private fun parseAllowedWebUri(rawUrl: String): URI? {
        if (rawUrl.isEmpty() || rawUrl.length > MAX_URL_LENGTH) return null
        if (rawUrl.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null
        val uri = try {
            URI(rawUrl)
        } catch (_: Exception) {
            return null
        }
        if (uri.isOpaque || uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) return null
        val origin = originOf(uri) ?: return null
        return if (isSchemeAllowed(origin)) uri else null
    }

    private fun originOf(uri: URI): WebOrigin? {
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "https" && scheme != "http") return null
        val host = normalizeHost(uri.host) ?: return null
        val port = when {
            uri.port != -1 -> uri.port
            scheme == "https" -> 443
            else -> 80
        }
        if (port !in 1..65535) return null
        return WebOrigin(scheme, host, port)
    }

    private fun isSchemeAllowed(origin: WebOrigin): Boolean {
        if (origin.scheme == "https") return true
        return allowLocalHttp && origin.scheme == "http" && origin.host in LOCAL_HOSTS
    }

    companion object {
        private const val MAX_URL_LENGTH = 65_536
        private val LOCAL_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2")

        fun parse(rawSiteOrigin: String, allowLocalHttp: Boolean): SitePolicy {
            require(rawSiteOrigin.isNotEmpty() && rawSiteOrigin == rawSiteOrigin.trim()) {
                "门厅源不能为空或包含首尾空白"
            }
            require(rawSiteOrigin.none { it.isWhitespace() || it.isISOControl() || it == '\\' || it == '"' }) {
                "门厅源包含非法字符"
            }
            val uri = URI(rawSiteOrigin)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
                ?: throw IllegalArgumentException("门厅源缺少协议")
            val host = normalizeHost(uri.host)
                ?: throw IllegalArgumentException("门厅源缺少主机名")
            val localHttp = allowLocalHttp && scheme == "http" && host in LOCAL_HOSTS
            require(scheme == "https" || localHttp) {
                "门厅源必须使用 HTTPS"
            }
            require(uri.rawUserInfo == null && uri.rawAuthority?.contains('@') != true) {
                "门厅源不能包含账号信息"
            }
            require(uri.rawQuery == null && uri.rawFragment == null) {
                "门厅源不能包含查询参数或片段"
            }
            require(uri.rawPath.isNullOrEmpty() || uri.rawPath == "/") {
                "门厅源不能包含子路径"
            }
            val port = when {
                uri.port != -1 -> uri.port
                scheme == "https" -> 443
                else -> 80
            }
            require(port in 1..65535) { "门厅源端口非法" }
            val origin = WebOrigin(scheme, host, port)
            return SitePolicy("${origin.formatted}/", origin, allowLocalHttp)
        }

        private fun normalizeHost(rawHost: String?): String? {
            val host = rawHost?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return null
            if (host.isEmpty() || host.startsWith('.') || host.contains("..")) return null
            if (host.any { it.isWhitespace() || it.isISOControl() || it == '/' || it == '\\' || it == '@' }) {
                return null
            }
            return host
        }
    }
}
