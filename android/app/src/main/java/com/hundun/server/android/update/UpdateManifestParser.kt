package com.hundun.server.android.update

import org.json.JSONObject

object UpdateManifestParser {
    const val SCHEMA_VERSION = 1
    private const val MAX_BODY_CHARS = 16 * 1024

    fun parse(body: String, expectedVersionName: String? = null): UpdateParseResult {
        if (body.isEmpty() || body.length > MAX_BODY_CHARS) return UpdateParseResult.Invalid
        val root = try {
            JSONObject(body)
        } catch (_: Exception) {
            return UpdateParseResult.Invalid
        }
        if (strictInt(root, "schema") != SCHEMA_VERSION) return UpdateParseResult.Invalid
        val versionCode = strictInt(root, "versionCode") ?: return UpdateParseResult.Invalid
        val minSupportedVersionCode = strictInt(root, "minSupportedVersionCode")
            ?: return UpdateParseResult.Invalid
        val sizeBytes = strictLong(root, "sizeBytes") ?: return UpdateParseResult.Invalid
        val versionName = root.opt("versionName") as? String ?: return UpdateParseResult.Invalid
        if (expectedVersionName != null && versionName != expectedVersionName) {
            return UpdateParseResult.Invalid
        }
        val sha256 = root.opt("sha256") as? String ?: return UpdateParseResult.Invalid
        val apkAsset = root.opt("apkAsset") as? String ?: return UpdateParseResult.Invalid
        val notes = if (root.has("notes")) {
            root.opt("notes") as? String ?: return UpdateParseResult.Invalid
        } else {
            ""
        }

        val manifest = UpdateRules.validate(
            versionCode = versionCode,
            versionName = versionName,
            minSupportedVersionCode = minSupportedVersionCode,
            sha256 = sha256,
            sizeBytes = sizeBytes,
            apkAsset = apkAsset,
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
