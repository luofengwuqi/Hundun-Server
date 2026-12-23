package com.hundun.server.android.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesAndParserTest {
    private val sha = "a".repeat(64)

    @Test
    fun parsesValidReleaseResponse() {
        val result = UpdateManifestParser.parse(
            """
            {
              "code": 0,
              "message": "ok",
              "data": {
                "versionCode": 2,
                "versionName": "1.0.1",
                "minSupportedVersionCode": 1,
                "sha256": "$sha",
                "sizeBytes": 12345678,
                "apkUrl": "/api/app/download/2",
                "notes": "修复手机端返回与布局问题"
              }
            }
            """.trimIndent(),
        )
        val release = result as UpdateParseResult.Release
        assertEquals(2, release.manifest.versionCode)
        assertEquals("1.0.1", release.manifest.versionName)
        assertEquals(1, release.manifest.minSupportedVersionCode)
        assertEquals(sha, release.manifest.sha256)
        assertEquals(12_345_678L, release.manifest.sizeBytes)
        assertEquals("/api/app/download/2", release.manifest.apkPath)
        assertEquals("修复手机端返回与布局问题", release.manifest.notes)
    }

    @Test
    fun treatsNullDataAsNoRelease() {
        assertEquals(
            UpdateParseResult.NoRelease,
            UpdateManifestParser.parse("""{"code":0,"message":"ok","data":null}"""),
        )
    }

    @Test
    fun rejectsMalformedOrInconsistentResponses() {
        val invalidBodies = listOf(
            "",
            "{broken",
            """{"message":"ok","data":null}""",
            """{"code":1,"message":"bad","data":null}""",
            """{"code":"0","message":"ok","data":null}""",
            """{"code":0,"message":"ok"}""",
            """{"code":0,"message":"ok","data":"none"}""",
            validBody().replace("\"versionCode\": 2", "\"versionCode\": \"2\""),
            validBody(versionName = " 1.0.1"),
            validBody(minSupported = 3),
            validBody(sha = sha.uppercase()),
            validBody().replace("\"sizeBytes\": 12345678", "\"sizeBytes\": \"12345678\""),
            validBody(apkUrl = "/api/app/download/3"),
            validBody(apkUrl = "https://evil.example/api/app/download/2"),
            validBody(notes = "x".repeat(2001)),
        )
        invalidBodies.forEach { body ->
            assertEquals(body, UpdateParseResult.Invalid, UpdateManifestParser.parse(body))
        }
    }

    @Test
    fun validatesManifestFieldsAndUrlContract() {
        val valid = UpdateRules.validate(
            versionCode = 2,
            versionName = "1.0.1",
            minSupportedVersionCode = 1,
            sha256 = sha,
            sizeBytes = 100L,
            apkPath = "/api/app/download/2",
            notes = "",
        )
        assertEquals(2, valid?.versionCode)

        assertNull(
            UpdateRules.validate(
                0, "1.0.0", 0, sha, 100L, "/api/app/download/1", "",
            ),
        )
        assertNull(
            UpdateRules.validate(
                2, "1.0.1", 3, sha, 100L, "/api/app/download/2", "",
            ),
        )
        assertNull(
            UpdateRules.validate(
                2, "1.0.1", 1, sha, 0L, "/api/app/download/2", "",
            ),
        )
        assertNull(
            UpdateRules.validate(
                2, "1.0.1", 1, sha, 100L, "/api/app/download/2?x=1", "",
            ),
        )
    }

    @Test
    fun evaluatesVersionAndMinimumSupport() {
        val manifest = manifest(versionCode = 3, minSupported = 2)

        assertTrue(UpdateRules.evaluate(1, manifest) is UpdateDecision.Available)
        val required = UpdateRules.evaluate(1, manifest) as UpdateDecision.Available
        assertTrue(required.required)

        val optional = UpdateRules.evaluate(2, manifest) as UpdateDecision.Available
        assertFalse(optional.required)

        assertEquals(UpdateDecision.UpToDate, UpdateRules.evaluate(3, manifest))
        assertEquals(UpdateDecision.UpToDate, UpdateRules.evaluate(4, manifest))
    }

    @Test
    fun skipsOnlyTheExplicitlyDeferredVersion() {
        val manifest = manifest(versionCode = 2, minSupported = 1)

        assertFalse(UpdateRules.shouldNotifyAuto(manifest, skippedVersionCode = 2))
        assertTrue(UpdateRules.shouldNotifyAuto(manifest, skippedVersionCode = 1))
        assertTrue(UpdateRules.shouldNotifyAuto(manifest, skippedVersionCode = 0))
    }

    private fun manifest(versionCode: Int, minSupported: Int): UpdateManifest {
        return UpdateManifest(
            versionCode = versionCode,
            versionName = "1.0.$versionCode",
            minSupportedVersionCode = minSupported,
            sha256 = sha,
            sizeBytes = 100L,
            apkPath = "/api/app/download/$versionCode",
            notes = "",
        )
    }

    private fun validBody(
        versionCode: Int = 2,
        versionName: String = "1.0.1",
        minSupported: Int = 1,
        sha: String = this.sha,
        sizeBytes: Long = 12345678L,
        apkUrl: String = "/api/app/download/2",
        notes: String = "修复",
    ): String {
        return """
            {
              "code": 0,
              "message": "ok",
              "data": {
                "versionCode": $versionCode,
                "versionName": "$versionName",
                "minSupportedVersionCode": $minSupported,
                "sha256": "$sha",
                "sizeBytes": $sizeBytes,
                "apkUrl": "$apkUrl",
                "notes": "$notes"
              }
            }
        """.trimIndent()
    }
}
