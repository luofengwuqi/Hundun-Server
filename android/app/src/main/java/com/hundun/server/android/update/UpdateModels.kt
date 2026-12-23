package com.hundun.server.android.update

data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val minSupportedVersionCode: Int,
    val sha256: String,
    val sizeBytes: Long,
    val apkPath: String,
    val notes: String,
)

sealed interface UpdateParseResult {
    data object NoRelease : UpdateParseResult
    data class Release(val manifest: UpdateManifest) : UpdateParseResult
    data object Invalid : UpdateParseResult
}

sealed interface UpdateDecision {
    data object UpToDate : UpdateDecision
    data class Available(
        val manifest: UpdateManifest,
        val required: Boolean,
    ) : UpdateDecision
}

object UpdateRules {
    const val MAX_NOTES_LENGTH = 2000
    private const val MAX_VERSION_NAME_LENGTH = 128
    private val SHA256_PATTERN = Regex("^[0-9a-f]{64}$")

    fun validate(
        versionCode: Int,
        versionName: String,
        minSupportedVersionCode: Int,
        sha256: String,
        sizeBytes: Long,
        apkPath: String,
        notes: String,
    ): UpdateManifest? {
        if (versionCode <= 0) return null
        if (minSupportedVersionCode < 0 || minSupportedVersionCode > versionCode) return null
        if (versionName.isBlank() || versionName.length > MAX_VERSION_NAME_LENGTH) return null
        if (versionName != versionName.trim() || versionName.any { it.isISOControl() }) return null
        if (!SHA256_PATTERN.matches(sha256)) return null
        if (sizeBytes <= 0L) return null
        if (notes.length > MAX_NOTES_LENGTH || notes.indexOf('\u0000') >= 0) return null
        if (apkPath != "/api/app/download/$versionCode") return null
        return UpdateManifest(
            versionCode = versionCode,
            versionName = versionName,
            minSupportedVersionCode = minSupportedVersionCode,
            sha256 = sha256,
            sizeBytes = sizeBytes,
            apkPath = apkPath,
            notes = notes,
        )
    }

    fun evaluate(currentVersionCode: Int, manifest: UpdateManifest): UpdateDecision {
        if (manifest.versionCode <= currentVersionCode) return UpdateDecision.UpToDate
        return UpdateDecision.Available(
            manifest = manifest,
            required = currentVersionCode < manifest.minSupportedVersionCode,
        )
    }

    fun shouldNotifyAuto(manifest: UpdateManifest, skippedVersionCode: Int): Boolean {
        return manifest.versionCode != skippedVersionCode
    }
}
