package com.hundun.server.android.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest

enum class UpdateError {
    STORAGE_LOW,
    NETWORK,
    SIZE_MISMATCH,
    HASH_MISMATCH,
    APK_INVALID,
    PACKAGE_MISMATCH,
    SIGNATURE_MISMATCH,
    IO,
}

sealed interface PrepareResult {
    data class Ready(
        val file: File,
        val manifest: UpdateManifest,
    ) : PrepareResult

    data object Cancelled : PrepareResult
    data class Failed(val error: UpdateError) : PrepareResult
}

class UpdatePackagePreparer(
    private val context: Context,
    private val userAgent: String,
) {
    private val updateDir = File(context.cacheDir, UPDATE_DIR_NAME)

    @Volatile
    private var activeConnection: HttpURLConnection? = null

    fun cancelActive() {
        activeConnection?.disconnect()
    }

    fun prepare(
        download: UpdateDownload,
        onProgress: (downloaded: Long, total: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): PrepareResult {
        val manifest = download.manifest
        val initialUri = runCatching { URI(download.apkUrl) }.getOrNull()
            ?: return PrepareResult.Failed(UpdateError.NETWORK)
        if (!UpdateDownloadPolicy.isAllowedUrl(download.provider, download.apkUrl)) {
            return PrepareResult.Failed(UpdateError.NETWORK)
        }

        if (!ensureUpdateDir()) return PrepareResult.Failed(UpdateError.IO)
        clearUpdateDir()
        val usableSpace = updateDir.usableSpace
        if (usableSpace < manifest.sizeBytes ||
            usableSpace - manifest.sizeBytes < SPACE_MARGIN_BYTES
        ) {
            return PrepareResult.Failed(UpdateError.STORAGE_LOW)
        }

        val tempFile = File(updateDir, ".hundun-${manifest.versionCode}.apk.tmp")
        val finalFile = File(updateDir, "hundun-server-${manifest.versionCode}.apk")
        var completed = false
        var connection: HttpURLConnection? = null
        try {
            var target = initialUri
            var redirects = 0
            var response: HttpURLConnection? = null
            while (true) {
                if (isCancelled()) return PrepareResult.Cancelled
                val current = (URL(target.toASCIIString()).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("Accept", APK_MIME_TYPE)
                    setRequestProperty("Accept-Encoding", "identity")
                    setRequestProperty("User-Agent", userAgent)
                }
                connection = current
                activeConnection = current
                val status = try {
                    current.responseCode
                } catch (_: IOException) {
                    return if (isCancelled()) {
                        PrepareResult.Cancelled
                    } else {
                        PrepareResult.Failed(UpdateError.NETWORK)
                    }
                }
                if (status == HttpURLConnection.HTTP_OK) {
                    response = current
                    break
                }
                if (status in REDIRECT_STATUSES && redirects < UpdateDownloadPolicy.MAX_REDIRECTS) {
                    val next = UpdateDownloadPolicy.resolveRedirect(
                        download.provider,
                        target,
                        current.getHeaderField("Location"),
                    )
                    current.disconnect()
                    connection = null
                    activeConnection = null
                    if (next == null) return PrepareResult.Failed(UpdateError.NETWORK)
                    target = next
                    redirects++
                    continue
                }
                current.disconnect()
                connection = null
                activeConnection = null
                return PrepareResult.Failed(UpdateError.NETWORK)
            }
            val active = response ?: return PrepareResult.Failed(UpdateError.NETWORK)
            connection = active
            activeConnection = active
            if (isCancelled()) return PrepareResult.Cancelled
            if (active.responseCode != HttpURLConnection.HTTP_OK) {
                return PrepareResult.Failed(UpdateError.NETWORK)
            }
            val declaredLength = active.contentLengthLong
            if (declaredLength != -1L && declaredLength != manifest.sizeBytes) {
                return PrepareResult.Failed(UpdateError.SIZE_MISMATCH)
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            var lastReported = 0L
            active.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        if (isCancelled()) return PrepareResult.Cancelled
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > manifest.sizeBytes) {
                            return PrepareResult.Failed(UpdateError.SIZE_MISMATCH)
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        if (total - lastReported >= PROGRESS_STEP_BYTES || total == manifest.sizeBytes) {
                            onProgress(total, manifest.sizeBytes)
                            lastReported = total
                        }
                    }
                }
            }
            if (isCancelled()) return PrepareResult.Cancelled
            if (total != manifest.sizeBytes) {
                return PrepareResult.Failed(UpdateError.SIZE_MISMATCH)
            }
            val actualHash = digest.digest().toHex()
            if (!CryptoUtils.hexEquals(manifest.sha256, actualHash)) {
                return PrepareResult.Failed(UpdateError.HASH_MISMATCH)
            }

            val verificationError = ApkVerifier(context).verify(tempFile, manifest)
            if (verificationError != null) {
                return PrepareResult.Failed(verificationError)
            }

            if (finalFile.exists() && !finalFile.delete()) {
                return PrepareResult.Failed(UpdateError.IO)
            }
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                if (!tempFile.delete()) {
                    tempFile.deleteOnExit()
                }
            }
            completed = true
            onProgress(manifest.sizeBytes, manifest.sizeBytes)
            return PrepareResult.Ready(finalFile, manifest)
        } catch (_: IOException) {
            return if (isCancelled()) {
                PrepareResult.Cancelled
            } else {
                PrepareResult.Failed(UpdateError.NETWORK)
            }
        } catch (_: Exception) {
            return if (isCancelled()) {
                PrepareResult.Cancelled
            } else {
                PrepareResult.Failed(UpdateError.IO)
            }
        } finally {
            activeConnection = null
            connection?.disconnect()
            if (!completed) {
                tempFile.delete()
            }
        }
    }

    private fun ensureUpdateDir(): Boolean {
        return try {
            updateDir.exists() && updateDir.isDirectory || updateDir.mkdirs()
        } catch (_: Exception) {
            false
        }
    }

    private fun clearUpdateDir() {
        updateDir.listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    private fun ByteArray.toHex(): String {
        val output = CharArray(size * 2)
        val chars = "0123456789abcdef"
        forEachIndexed { index, byte ->
            val value = byte.toInt() and 0xFF
            output[index * 2] = chars[value ushr 4]
            output[index * 2 + 1] = chars[value and 0x0F]
        }
        return String(output)
    }

    companion object {
        private const val UPDATE_DIR_NAME = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val BUFFER_SIZE = 64 * 1024
        private const val PROGRESS_STEP_BYTES = 256L * 1024L
        private const val SPACE_MARGIN_BYTES = 1024L * 1024L
        private val REDIRECT_STATUSES = setOf(301, 302, 303, 307, 308)
    }
}

class ApkVerifier(
    private val context: Context,
) {
    private val packageManager: PackageManager
        get() = context.packageManager

    fun verify(apkFile: File, manifest: UpdateManifest): UpdateError? {
        if (!apkFile.isFile || apkFile.length() != manifest.sizeBytes) {
            return UpdateError.APK_INVALID
        }
        val packageName = context.packageName
        val installedInfo = try {
            packageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } catch (_: Exception) {
            return UpdateError.APK_INVALID
        }
        val archiveInfo = archiveInfo(apkFile) ?: return UpdateError.APK_INVALID
        if (archiveInfo.packageName != packageName) {
            return UpdateError.PACKAGE_MISMATCH
        }
        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        val installedVersionCode = PackageInfoCompat.getLongVersionCode(installedInfo)
        if (archiveVersionCode != manifest.versionCode.toLong() ||
            archiveVersionCode <= installedVersionCode
        ) {
            return UpdateError.PACKAGE_MISMATCH
        }
        if (archiveInfo.versionName != manifest.versionName) {
            return UpdateError.PACKAGE_MISMATCH
        }
        val installedSigners = signerDigests(installedInfo)
        val archiveSigners = signerDigests(archiveInfo)
        if (installedSigners.isEmpty() || archiveSigners != installedSigners) {
            return UpdateError.SIGNATURE_MISMATCH
        }
        return null
    }

    private fun archiveInfo(apkFile: File): PackageInfo? {
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun packageInfo(packageName: String, flags: Int): PackageInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, flags)
        }
    }

    private fun signerDigests(info: PackageInfo): Set<String> {
        return try {
            val signatures = info.signingInfo?.apkContentsSigners
            signatures?.map { CryptoUtils.sha256Hex(it.toByteArray()) }?.toSet().orEmpty()
        } catch (_: Exception) {
            emptySet()
        }
    }
}
