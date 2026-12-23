package com.hundun.server.android.update

import org.json.JSONObject

object UpdateManifestParser {
    private const val MAX_BODY_CHARS = 64 * 1024

    fun parse(body: String): UpdateParseResult {
        if (body.isEmpty() || body.length > MAX_BODY_CHARS) return UpdateParseResult.Invalid
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            return UpdateParseResult.Invalid
        }
        val code = root.opt("code") as? Int ?: return UpdateParseResult.Invalid
        if (code != 0) return UpdateParseResult.Invalid
        val data = root.opt("data") ?: return UpdateParseResult.Invalid
        if (data == JSONObject.NULL) return UpdateParseResult.NoRelease
        if (data !is JSONObject) return UpdateParseResult.Invalid

        val versionCode = strictInt(data, "versionCode") ?: return UpdateParseResult.Invalid
        val minSupportedVersionCode = strictInt(data, "minSupportedVersionCode")
            ?: return UpdateParseResult.Invalid
        val sizeBytes = strictLong(data, "sizeBytes") ?: return UpdateParseResult.Invalid
        val versionName = data.opt("versionName") as? String ?: return UpdateParseResult.Invalid
        val sha256 = data.opt("sha256") as? String ?: return UpdateParseResult.Invalid
        val apkUrl = data.opt("apkUrl") as? String ?: return UpdateParseResult.Invalid
        val notes = data.opt("notes") as? String ?: return UpdateParseResult.Invalid

        val manifest = UpdateRules.validate(
            versionCode = versionCode,
            versionName = versionName,
            minSupportedVersionCode = minSupportedVersionCode,
            sha256 = sha256,
            sizeBytes = sizeBytes,
            apkPath = apkUrl,
            notes = notes,
        ) ?: return UpdateParseResult.Invalid
        return UpdateParseResult.Release(manifest)
    }

    private fun strictInt(obj: JSONObject, key: String): Int? {
        return when (val value = obj.opt(key)) {
            is Int -> value
            is Long -> value.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()
            else -> null
        }
    }

    private fun strictLong(obj: JSONObject, key: String): Long? {
        return when (val value = obj.opt(key)) {
            is Int -> value.toLong()
            is Long -> value
            else -> null
        }
    }
}
