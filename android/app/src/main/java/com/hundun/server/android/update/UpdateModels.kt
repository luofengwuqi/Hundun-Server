package com.hundun.server.android.update

enum class UpdateProvider(val displayName: String) {
    GITHUB("GitHub"),
    GITEE("Gitee"),
}

data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val minSupportedVersionCode: Int,
    val sha256: String,
    val sizeBytes: Long,
    val apkAsset: String,
    val notes: String,
)

data class UpdateDownload(
    val provider: UpdateProvider,
    val manifest: UpdateManifest,
    val apkUrl: String,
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
    private val VERSION_NAME_PATTERN = Regex("^(20\\d{2}|21[0-4]\\d)\\.([1-4])\\.([1-9]\\d{0,3})$")
    private val SHA256_PATTERN = Regex("^[0-9a-f]{64}$")

    fun versionCodeFor(versionName: String): Int? {
        val match = VERSION_NAME_PATTERN.matchEntire(versionName) ?: return null
        val year = match.groupValues[1].toLong()
        val quarter = match.groupValues[2].toLong()
        val sequence = match.groupValues[3].toLong()
        val code = year * 1_000_000L + quarter * 10_000L + sequence
        return code.takeIf { it in 1..Int.MAX_VALUE }?.toInt()
    }

    fun apkAssetFor(versionName: String): String = "hundun-server-$versionName.apk"

    fun validate(
        versionCode: Int,
        versionName: String,
        minSupportedVersionCode: Int,
        sha256: String,
        sizeBytes: Long,
        apkAsset: String,
        notes: String,
    ): UpdateManifest? {
        val expectedVersionCode = versionCodeFor(versionName) ?: return null
        if (versionCode != expectedVersionCode) return null
        if (minSupportedVersionCode < 0 || minSupportedVersionCode > versionCode) return null
        if (!SHA256_PATTERN.matches(sha256)) return null
        if (sizeBytes <= 0L) return null
        if (notes.length > MAX_NOTES_LENGTH || notes.indexOf('\u0000') >= 0) return null
        if (apkAsset != apkAssetFor(versionName)) return null
        return UpdateManifest(
            versionCode = versionCode,
            versionName = versionName,
            minSupportedVersionCode = minSupportedVersionCode,
            sha256 = sha256,
            sizeBytes = sizeBytes,
            apkAsset = apkAsset,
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
