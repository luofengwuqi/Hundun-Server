package com.hundun.server.android.update

import org.json.JSONArray

data class ReleaseEntry(
    val provider: UpdateProvider,
    val versionCode: Int,
    val versionName: String,
    val manifestUrl: String,
    val apkUrl: String,
)

object ReleaseListParser {
    const val MANIFEST_ASSET_NAME = "hundun-update.json"
    private const val MAX_BODY_CHARS = 512 * 1024
    private const val MAX_RELEASES = 20

    fun parse(provider: UpdateProvider, body: String): List<ReleaseEntry>? {
        if (body.isBlank() || body.length > MAX_BODY_CHARS) return null
        val releases = try {
            JSONArray(body)
        } catch (_: Exception) {
            return null
        }
        val entries = mutableListOf<ReleaseEntry>()
        for (index in 0 until minOf(releases.length(), MAX_RELEASES)) {
            val release = releases.optJSONObject(index) ?: continue
            if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) continue
            val versionName = versionNameFromTag(release.optString("tag_name")) ?: continue
            val versionCode = UpdateRules.versionCodeFor(versionName) ?: continue
            val assets = release.optJSONArray("assets") ?: continue
            val expectedApk = UpdateRules.apkAssetFor(versionName)
            var manifestUrl: String? = null
            var apkUrl: String? = null
            for (assetIndex in 0 until assets.length()) {
                val asset = assets.optJSONObject(assetIndex) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (!UpdateDownloadPolicy.isAllowedUrl(provider, url)) continue
                if (name == MANIFEST_ASSET_NAME) manifestUrl = url
                if (name == expectedApk) apkUrl = url
            }
            if (manifestUrl != null && apkUrl != null) {
                entries += ReleaseEntry(
                    provider = provider,
                    versionCode = versionCode,
                    versionName = versionName,
                    manifestUrl = manifestUrl,
                    apkUrl = apkUrl,
                )
            }
        }
        return entries.distinctBy { it.versionName }.sortedByDescending { it.versionCode }
    }

    private fun versionNameFromTag(tag: String): String? {
        if (tag.isEmpty() || tag.length > 32) return null
        return if (tag.startsWith("v")) tag.substring(1) else tag
    }
}
