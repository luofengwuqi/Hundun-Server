package com.hundun.server.android.update

import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateClientTest {
    private val requests = mutableListOf<String>()
    private val giteeResponses = releaseResponses(GITEE_LIST, GITEE_RELEASE)
    private val githubResponses = releaseResponses(GITHUB_LIST, GITHUB_RELEASE)

    @Test
    fun usesGiteeWithoutContactingGithubWhenBothMirrorsHaveTheRelease() {
        val result = client(giteeResponses + githubResponses).check()

        assertDownload(result, UpdateProvider.GITEE, GITEE_RELEASE)
        assertEquals(listOf(GITEE_LIST, "$GITEE_RELEASE/hundun-update.json"), requests)
    }

    @Test
    fun fallsBackToGithubAfterGiteeTimesOut() {
        val result = client(githubResponses).check()

        assertDownload(result, UpdateProvider.GITHUB, GITHUB_RELEASE)
        assertEquals(listOf(GITEE_LIST, GITHUB_LIST, "$GITHUB_RELEASE/hundun-update.json"), requests)
    }

    @Test
    fun fallsBackToGithubWhenGiteeHasNoRelease() {
        val result = client(githubResponses + (GITEE_LIST to "[]")).check()

        assertDownload(result, UpdateProvider.GITHUB, GITHUB_RELEASE)
        assertEquals(listOf(GITEE_LIST, GITHUB_LIST, "$GITHUB_RELEASE/hundun-update.json"), requests)
    }

    @Test
    fun fallsBackToGithubWhenGiteeManifestIsInvalid() {
        val responses = giteeResponses + githubResponses + ("$GITEE_RELEASE/hundun-update.json" to "{}")
        val result = client(responses).check()

        assertDownload(result, UpdateProvider.GITHUB, GITHUB_RELEASE)
        assertEquals(
            listOf(GITEE_LIST, "$GITEE_RELEASE/hundun-update.json", GITHUB_LIST, "$GITHUB_RELEASE/hundun-update.json"),
            requests,
        )
    }

    @Test
    fun reportsNoReleaseWhenGiteeListIsEmptyAndGithubTimesOut() {
        val result = client(mapOf(GITEE_LIST to "[]")).check()

        assertEquals(UpdateCheckResult.NoRelease, result)
        assertEquals(listOf(GITEE_LIST, GITHUB_LIST), requests)
    }

    @Test
    fun reportsFailureWhenNeitherMirrorCanBeReached() {
        val result = client(emptyMap()).check()

        assertEquals(UpdateCheckResult.Failed, result)
        assertEquals(listOf(GITEE_LIST, GITHUB_LIST), requests)
    }

    private fun client(responses: Map<String, String>): UpdateClient = UpdateClient("Hundun Test") { target ->
        val address = target.toASCIIString()
        requests.add(address)
        val body = responses[address] ?: throw SocketTimeoutException()
        TestConnection(target, body)
    }

    private fun assertDownload(result: UpdateCheckResult, provider: UpdateProvider, releaseUrl: String) {
        val download = (result as UpdateCheckResult.Available).download
        assertEquals(provider, download.provider)
        assertEquals(VERSION_NAME, download.manifest.versionName)
        assertEquals("$releaseUrl/$APK_ASSET", download.apkUrl)
    }

    private fun releaseResponses(apiUrl: String, releaseUrl: String): Map<String, String> = mapOf(
        apiUrl to """
            [{
              "tag_name": "v$VERSION_NAME",
              "assets": [
                {"name": "hundun-update.json", "browser_download_url": "$releaseUrl/hundun-update.json"},
                {"name": "$APK_ASSET", "browser_download_url": "$releaseUrl/$APK_ASSET"}
              ]
            }]
        """.trimIndent(),
        "$releaseUrl/hundun-update.json" to """
            {
              "schema": 1,
              "versionName": "$VERSION_NAME",
              "versionCode": 2027010001,
              "minSupportedVersionCode": 2026040001,
              "sha256": "${"a".repeat(64)}",
              "sizeBytes": 1024,
              "apkAsset": "$APK_ASSET"
            }
        """.trimIndent(),
    )

    private class TestConnection(target: URI, private val body: String) : HttpURLConnection(target.toURL()) {
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
        override fun getResponseCode() = HTTP_OK
        override fun getContentType() = "application/json"
        override fun getInputStream() = ByteArrayInputStream(body.toByteArray(Charsets.UTF_8))
    }

    private companion object {
        const val REPOSITORY = "luofengwuqi/Hundun-Server"
        const val VERSION_NAME = "2027.1.1"
        const val APK_ASSET = "hundun-server-$VERSION_NAME.apk"
        const val GITEE_LIST = "https://gitee.com/api/v5/repos/$REPOSITORY/releases?per_page=10"
        const val GITHUB_LIST = "https://api.github.com/repos/$REPOSITORY/releases?per_page=10"
        const val GITEE_RELEASE = "https://gitee.com/$REPOSITORY/releases/download/v$VERSION_NAME"
        const val GITHUB_RELEASE = "https://github.com/$REPOSITORY/releases/download/v$VERSION_NAME"
    }
}
