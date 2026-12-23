package com.hundun.server.android.files

import android.content.ContentResolver
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import com.hundun.server.android.browser.SitePolicy
import java.net.HttpURLConnection
import java.net.URI

class SiteFileDownloader(
    private val resolver: ContentResolver,
    private val sitePolicy: SitePolicy,
) {
    fun download(
        url: String,
        fileName: String,
        mimeType: String?,
        userAgent: String?,
        cookieForUrl: (String) -> String?,
    ): Boolean {
        var target = URI(url)
        repeat(MAX_REDIRECTS + 1) {
            if (Thread.currentThread().isInterrupted) return false
            val connection = (target.toURL().openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                useCaches = false
                setRequestProperty("Accept-Encoding", "identity")
                userAgent.headerValue()?.let { setRequestProperty("User-Agent", it) }
                cookieForUrl(target.toASCIIString()).headerValue()?.let {
                    setRequestProperty("Cookie", it)
                }
            }
            try {
                when (connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> return save(connection, fileName, mimeType)
                    in REDIRECT_STATUSES -> {
                        val location = connection.getHeaderField("Location") ?: return false
                        target = sitePolicy.resolveDownloadRedirect(target, location) ?: return false
                    }
                    else -> return false
                }
            } finally {
                connection.disconnect()
            }
        }
        return false
    }

    private fun save(connection: HttpURLConnection, fileName: String, mimeType: String?): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType.headerValue() ?: "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val destination = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
        var published = false
        try {
            val expected = connection.contentLengthLong
            var written = 0L
            connection.inputStream.use { input ->
                val output = resolver.openOutputStream(destination) ?: return false
                output.use {
                    val buffer = ByteArray(64 * 1024)
                    while (!Thread.currentThread().isInterrupted) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        it.write(buffer, 0, count)
                        written += count
                    }
                }
            }
            if (Thread.currentThread().isInterrupted || (expected >= 0 && written != expected)) {
                return false
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            published = resolver.update(destination, values, null, null) == 1
            return published
        } finally {
            if (!published) runCatching { resolver.delete(destination, null, null) }
        }
    }

    private fun String?.headerValue(): String? =
        this?.takeIf { it.length <= 16 * 1024 && it.isNotBlank() && it.none(Char::isISOControl) }

    private companion object {
        const val MAX_REDIRECTS = 5
        val REDIRECT_STATUSES = setOf(301, 302, 303, 307, 308)
    }
}
