package com.hundun.server.android.browser

sealed interface LocalAssetDecision {
    data class Serve(val assetName: String) : LocalAssetDecision

    data object Network : LocalAssetDecision
}

/** 主站静态资源的本地路由决策：仅主站源 GET 请求参与；/api、/uploads、/admin/apps 恒走远端。 */
class LocalAssetRoutes(
    private val remotePathPrefixes: Set<String> = DEFAULT_REMOTE_PREFIXES,
) {
    fun resolve(
        method: String,
        isMainOrigin: Boolean,
        rawPath: String?,
        isMainFrame: Boolean,
    ): LocalAssetDecision {
        if (!method.equals(GET_METHOD, ignoreCase = true) || !isMainOrigin) {
            return LocalAssetDecision.Network
        }
        val path = normalizePath(rawPath) ?: return LocalAssetDecision.Network
        if (isRemotePath(path)) return LocalAssetDecision.Network
        val candidate = path.trimStart('/').trimEnd('/')
        val assetName = candidate.ifEmpty { INDEX_ASSET }
        if (!isSafeAssetName(assetName)) return LocalAssetDecision.Network
        if (isMainFrame && isSpaEntry(assetName)) return LocalAssetDecision.Serve(INDEX_ASSET)
        if (!path.endsWith('/') && isFrontendAsset(assetName)) {
            return LocalAssetDecision.Serve(assetName)
        }
        return LocalAssetDecision.Network
    }

    fun mimeTypeFor(assetName: String): String? {
        val extension = assetName.substringAfterLast('/')
            .substringAfterLast('.', "")
            .lowercase()
        return when (extension) {
            "html" -> "text/html"
            "js" -> "text/javascript"
            "css" -> "text/css"
            "svg" -> "image/svg+xml"
            "json", "map" -> "application/json"
            "txt" -> "text/plain"
            "woff2" -> "font/woff2"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "mp4" -> "video/mp4"
            "ico" -> "image/x-icon"
            else -> null
        }
    }

    fun encodingFor(mimeType: String): String? {
        return if (mimeType in TEXT_MIME_TYPES || mimeType == "image/svg+xml") "utf-8" else null
    }

    private fun normalizePath(rawPath: String?): String? {
        if (rawPath.isNullOrEmpty()) return "/"
        if (!rawPath.startsWith("/") || rawPath.contains("//")) return null
        if (rawPath.any { it.isWhitespace() || it.isISOControl() }) return null
        return rawPath
    }

    private fun isRemotePath(path: String): Boolean {
        return remotePathPrefixes.any { prefix -> path == prefix || path.startsWith("$prefix/") }
    }

    private fun isSafeAssetName(name: String): Boolean {
        if (name.isEmpty() || name.contains('\\')) return false
        return name.split('/').none { it.isEmpty() || it == "." || it == ".." }
    }

    private fun isSpaEntry(assetName: String): Boolean {
        return assetName.lowercase() in SPA_ENTRIES || SERVICE_HELP_PATH.matches(assetName)
    }

    private fun isFrontendAsset(assetName: String): Boolean {
        return assetName == "favicon.svg" || assetName.startsWith("assets/") || assetName.startsWith("logos/")
    }

    companion object {
        const val ASSET_DIR = "web"
        const val INDEX_ASSET = "index.html"
        val DEFAULT_REMOTE_PREFIXES = setOf("/api", "/uploads", "/admin/apps")
        private val SPA_ENTRIES = setOf(INDEX_ASSET, "login", "register", "write", "admin", "admin/host-monitor", "admin/gateway")
        private val SERVICE_HELP_PATH = Regex("services/[^/]+/help", RegexOption.IGNORE_CASE)
        private val TEXT_MIME_TYPES = setOf(
            "text/html",
            "text/javascript",
            "text/css",
            "application/json",
            "text/plain",
        )
        private const val GET_METHOD = "GET"
    }
}
