package com.hundun.server.android.browser

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import java.io.IOException

/** 主站静态资源本地供给；文件缺失或类型未知时返回 null，由 WebView 回退在线加载。 */
class LocalSiteAssets(
    context: Context,
    private val sitePolicy: SitePolicy,
) {
    private val assets = context.applicationContext.assets
    private val routes = LocalAssetRoutes()
    val available = try {
        assets.open("${LocalAssetRoutes.ASSET_DIR}/${LocalAssetRoutes.INDEX_ASSET}").use { it.read() != -1 }
    } catch (_: IOException) {
        false
    }

    fun intercept(request: WebResourceRequest): WebResourceResponse? {
        if (!available) return null
        val url = request.url ?: return null
        val method = request.method
        if (method.isNullOrEmpty()) return null
        val decision = routes.resolve(
            method = method,
            isMainOrigin = sitePolicy.isMainOrigin(url.toString()),
            rawPath = url.path,
            isMainFrame = request.isForMainFrame,
        )
        if (decision !is LocalAssetDecision.Serve) return null
        val mimeType = routes.mimeTypeFor(decision.assetName) ?: return null
        return try {
            val stream = assets.open("${LocalAssetRoutes.ASSET_DIR}/${decision.assetName}")
            WebResourceResponse(mimeType, routes.encodingFor(mimeType), stream).apply {
                responseHeaders = mutableMapOf("Cache-Control" to "no-store")
            }
        } catch (_: IOException) {
            null
        }
    }
}
