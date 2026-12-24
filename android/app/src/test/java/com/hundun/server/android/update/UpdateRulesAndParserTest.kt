package com.hundun.server.android.update

import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesAndParserTest {
    private val sha = "a".repeat(64)

    @Test
    fun mapsQuarterlyVersionNamesToMonotonicVersionCodes() {
        assertEquals(2_026_040_001, UpdateRules.versionCodeFor("2026.4.1"))
        assertEquals(2_026_040_002, UpdateRules.versionCodeFor("2026.4.2"))
        assertEquals(2_027_010_001, UpdateRules.versionCodeFor("2027.1.1"))
        assertTrue(
            UpdateRules.versionCodeFor("2027.1.1")!! > UpdateRules.versionCodeFor("2026.4.2")!!,
        )

        val invalid = listOf(
            "",
            "1.1.2",
            "2026.0.1",
            "2026.5.1",
            "2026.4.0",
            "2026.4.01",
            "2026.04.1",
            "2026.4.1-beta",
            " 2026.4.1",
            "2026.4.10000",
            "2148.1.1",
        )
        invalid.forEach { name ->
            assertNull(name, UpdateRules.versionCodeFor(name))
        }
    }

    @Test
    fun parsesStandaloneManifest() {
        val result = UpdateManifestParser.parse(validManifestBody())

        val release = result as UpdateParseResult.Release
        assertEquals(2_026_040_001, release.manifest.versionCode)
        assertEquals("2026.4.1", release.manifest.versionName)
        assertEquals(2_026_040_001, release.manifest.minSupportedVersionCode)
        assertEquals(sha, release.manifest.sha256)
        assertEquals(12_345_678L, release.manifest.sizeBytes)
        assertEquals("hundun-server-2026.4.1.apk", release.manifest.apkAsset)
        assertEquals("修复文件站登录与更新检查", release.manifest.notes)
    }

    @Test
    fun rejectsMalformedOrMismatchedManifests() {
        val invalidBodies = listOf(
            "",
            "{broken",
            "[]",
            validManifestBody().replace("\"schema\": 1", "\"schema\": 2"),
            validManifestBody().replace("\"schema\": 1,", ""),
            validManifestBody().replace("\"schema\": 1", "\"schema\": \"1\""),
            validManifestBody(versionCode = 2_026_040_002),
            validManifestBody(versionName = "2026.4.1-beta"),
            validManifestBody(minSupported = 2_026_040_002),
            validManifestBody(sha = sha.uppercase()),
            validManifestBody(sizeBytes = 0),
            validManifestBody(apkAsset = "hundun-server-2026.4.2.apk"),
            validManifestBody(notes = "x".repeat(2001)),
            validManifestBody().replace("\"sizeBytes\": 12345678", "\"sizeBytes\": \"12345678\""),
            validManifestBody().replace(
                "\"notes\": \"修复文件站登录与更新检查\"",
                "\"notes\": null",
            ),
        )
        invalidBodies.forEach { body ->
            assertEquals(body, UpdateParseResult.Invalid, UpdateManifestParser.parse(body))
        }
        assertEquals(
            UpdateParseResult.Invalid,
            UpdateManifestParser.parse(validManifestBody(), expectedVersionName = "2026.4.2"),
        )
    }

    @Test
    fun validatesVersionCodeAndApkAssetContract() {
        val valid = UpdateRules.validate(
            versionCode = 2_026_040_001,
            versionName = "2026.4.1",
            minSupportedVersionCode = 5,
            sha256 = sha,
            sizeBytes = 100L,
            apkAsset = "hundun-server-2026.4.1.apk",
            notes = "",
        )
        assertEquals(2_026_040_001, valid?.versionCode)

        assertNull(
            UpdateRules.validate(
                2_026_040_002, "2026.4.1", 5, sha, 100L, "hundun-server-2026.4.1.apk", "",
            ),
        )
        assertNull(
            UpdateRules.validate(
                2_026_040_001, "2026.4.1", 2_026_040_002, sha, 100L,
                "hundun-server-2026.4.1.apk", "",
            ),
        )
        assertNull(
            UpdateRules.validate(
                2_026_040_001, "2026.4.1", 5, sha, 0L, "hundun-server-2026.4.1.apk", "",
            ),
        )
        assertNull(
            UpdateRules.validate(
                2_026_040_001, "2026.4.1", 5, sha, 100L, "../hundun-server-2026.4.1.apk", "",
            ),
        )
    }

    @Test
    fun evaluatesVersionAndMinimumSupport() {
        val manifest = manifest(versionName = "2026.4.3", minSupported = 2_026_040_001)

        assertTrue(UpdateRules.evaluate(5, manifest) is UpdateDecision.Available)
        val required = UpdateRules.evaluate(5, manifest) as UpdateDecision.Available
        assertTrue(required.required)

        val optional = UpdateRules.evaluate(2_026_040_002, manifest) as UpdateDecision.Available
        assertFalse(optional.required)

        assertEquals(UpdateDecision.UpToDate, UpdateRules.evaluate(2_026_040_003, manifest))
        assertEquals(UpdateDecision.UpToDate, UpdateRules.evaluate(2_027_010_001, manifest))
    }

    @Test
    fun skipsOnlyTheExplicitlyDeferredVersion() {
        val manifest = manifest(versionName = "2026.4.2", minSupported = 2_026_040_001)

        assertFalse(UpdateRules.shouldNotifyAuto(manifest, skippedVersionCode = 2_026_040_002))
        assertTrue(UpdateRules.shouldNotifyAuto(manifest, skippedVersionCode = 2_026_040_001))
        assertTrue(UpdateRules.shouldNotifyAuto(manifest, skippedVersionCode = 0))
    }

    @Test
    fun parsesAndFiltersGithubAndGiteeReleaseLists() {
        val githubBody = """
            [
              {
                "tag_name": "v2026.4.2",
                "draft": true,
                "prerelease": false,
                "assets": [
                  {"name": "hundun-update.json", "browser_download_url": "https://github.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.2/hundun-update.json"},
                  {"name": "hundun-server-2026.4.2.apk", "browser_download_url": "https://github.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.2/hundun-server-2026.4.2.apk"}
                ]
              },
              {
                "tag_name": "v2026.4.3",
                "draft": false,
                "prerelease": true,
                "assets": [
                  {"name": "hundun-update.json", "browser_download_url": "https://github.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.3/hundun-update.json"},
                  {"name": "hundun-server-2026.4.3.apk", "browser_download_url": "https://github.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.3/hundun-server-2026.4.3.apk"}
                ]
              },
              {
                "tag_name": "v2026.4.1",
                "draft": false,
                "prerelease": false,
                "assets": [
                  {"name": "hundun-update.json", "browser_download_url": "https://github.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.1/hundun-update.json"},
                  {"name": "hundun-server-2026.4.1.apk", "browser_download_url": "https://github.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.1/hundun-server-2026.4.1.apk"}
                ]
              },
              {
                "tag_name": "not-a-version",
                "draft": false,
                "prerelease": false,
                "assets": []
              },
              {
                "tag_name": "v2026.4.4",
                "draft": false,
                "prerelease": false,
                "assets": [
                  {"name": "hundun-update.json", "browser_download_url": "https://evil.example/hundun-update.json"},
                  {"name": "hundun-server-2026.4.4.apk", "browser_download_url": "https://github.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.4/hundun-server-2026.4.4.apk"}
                ]
              }
            ]
        """.trimIndent()
        val github = ReleaseListParser.parse(UpdateProvider.GITHUB, githubBody)!!
        assertEquals(listOf("2026.4.1"), github.map { it.versionName })

        val giteeBody = """
            [
              {
                "tag_name": "v2026.4.1",
                "prerelease": false,
                "assets": [
                  {"name": "hundun-update.json", "browser_download_url": "https://gitee.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.1/hundun-update.json"},
                  {"name": "hundun-server-2026.4.1.apk", "browser_download_url": "https://gitee.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.1/hundun-server-2026.4.1.apk"}
                ]
              }
            ]
        """.trimIndent()
        val gitee = ReleaseListParser.parse(UpdateProvider.GITEE, giteeBody)!!
        assertEquals(listOf("2026.4.1"), gitee.map { it.versionName })
        assertEquals(UpdateProvider.GITEE, gitee.single().provider)

        assertNull(ReleaseListParser.parse(UpdateProvider.GITHUB, "{}"))
        assertNull(ReleaseListParser.parse(UpdateProvider.GITHUB, "not json"))
        assertEquals(emptyList<ReleaseEntry>(), ReleaseListParser.parse(UpdateProvider.GITHUB, "[]"))
    }

    @Test
    fun allowsRedirectsOnlyWithinTheSameProviderHosts() {
        val githubApi = "https://github.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.1/a.apk"
        val giteeApi = "https://gitee.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.1/a.apk"

        assertTrue(UpdateDownloadPolicy.isAllowedUrl(UpdateProvider.GITHUB, githubApi))
        assertTrue(
            UpdateDownloadPolicy.isAllowedUrl(
                UpdateProvider.GITHUB,
                "https://release-assets.githubusercontent.com/foo/bar",
            ),
        )
        assertTrue(UpdateDownloadPolicy.isAllowedUrl(UpdateProvider.GITEE, giteeApi))
        assertTrue(
            UpdateDownloadPolicy.isAllowedUrl(UpdateProvider.GITEE, "https://foruda.gitee.com/foo/bar"),
        )
        assertFalse(UpdateDownloadPolicy.isAllowedUrl(UpdateProvider.GITHUB, giteeApi))
        assertFalse(UpdateDownloadPolicy.isAllowedUrl(UpdateProvider.GITEE, githubApi))
        assertFalse(UpdateDownloadPolicy.isAllowedUrl(UpdateProvider.GITHUB, "http://github.com/a"))
        assertFalse(
            UpdateDownloadPolicy.isAllowedUrl(UpdateProvider.GITHUB, "https://user@github.com/a"),
        )
        assertFalse(
            UpdateDownloadPolicy.isAllowedUrl(UpdateProvider.GITHUB, "https://github.com:8443/a"),
        )
        assertFalse(
            UpdateDownloadPolicy.isAllowedUrl(
                UpdateProvider.GITHUB,
                "https://github.com.evil.example/a",
            ),
        )

        val resolved = UpdateDownloadPolicy.resolveRedirect(
            UpdateProvider.GITHUB,
            URI(githubApi),
            "/luofengwuqi/Hundun-Server/releases/download/v2026.4.1/b.apk",
        )
        assertEquals(
            "https://github.com/luofengwuqi/Hundun-Server/releases/download/v2026.4.1/b.apk",
            resolved.toString(),
        )
        assertNull(
            UpdateDownloadPolicy.resolveRedirect(
                UpdateProvider.GITHUB,
                URI(githubApi),
                "https://github.com.evil.example/b.apk",
            ),
        )
        assertNull(UpdateDownloadPolicy.resolveRedirect(UpdateProvider.GITHUB, URI(githubApi), null))
    }

    private fun manifest(versionName: String, minSupported: Int): UpdateManifest {
        return UpdateManifest(
            versionCode = UpdateRules.versionCodeFor(versionName)!!,
            versionName = versionName,
            minSupportedVersionCode = minSupported,
            sha256 = sha,
            sizeBytes = 100L,
            apkAsset = UpdateRules.apkAssetFor(versionName),
            notes = "",
        )
    }

    private fun validManifestBody(
        versionCode: Int = 2_026_040_001,
        versionName: String = "2026.4.1",
        minSupported: Int = 2_026_040_001,
        sha: String = this.sha,
        sizeBytes: Long = 12_345_678L,
        apkAsset: String = "hundun-server-2026.4.1.apk",
        notes: String = "修复文件站登录与更新检查",
    ): String {
        return """
            {
              "schema": 1,
              "versionCode": $versionCode,
              "versionName": "$versionName",
              "minSupportedVersionCode": $minSupported,
              "sha256": "$sha",
              "sizeBytes": $sizeBytes,
              "apkAsset": "$apkAsset",
              "notes": "$notes"
            }
        """.trimIndent()
    }
}
