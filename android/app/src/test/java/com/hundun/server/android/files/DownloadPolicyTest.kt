package com.hundun.server.android.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadPolicyTest {
    @Test
    fun sanitizesFileNamesAndBlocksTraversal() {
        assertEquals("hundun.apk", DownloadPolicy.sanitizeFileName("hundun.apk"))
        assertEquals("evil.apk", DownloadPolicy.sanitizeFileName("../../evil.apk"))
        assertEquals("evil.apk", DownloadPolicy.sanitizeFileName("C:\\temp\\evil.apk"))
        assertEquals("a_b.apk", DownloadPolicy.sanitizeFileName("a:b.apk"))
        assertEquals("a b.txt", DownloadPolicy.sanitizeFileName("  a\n\t b.txt  "))
        assertEquals("download", DownloadPolicy.sanitizeFileName(""))
        assertEquals("download", DownloadPolicy.sanitizeFileName(".."))
        assertEquals("download", DownloadPolicy.sanitizeFileName("/"))

        val longName = DownloadPolicy.sanitizeFileName("a".repeat(200) + ".apk")
        assertEquals(120, longName.length)
        assertEquals(".apk", longName.takeLast(4))
    }

    @Test
    fun parsesCommonContentDispositionHeaders() {
        assertEquals(
            "hundun-server-2.apk",
            DownloadPolicy.parseContentDispositionFileName(
                "attachment; filename=\"hundun-server-2.apk\"",
            ),
        )
        assertEquals(
            "a \"quoted\".apk",
            DownloadPolicy.parseContentDispositionFileName(
                "attachment; filename=\"a \\\"quoted\\\".apk\"",
            ),
        )
        assertEquals(
            "更新.apk",
            DownloadPolicy.parseContentDispositionFileName(
                "attachment; filename*=UTF-8''%E6%9B%B4%E6%96%B0.apk",
            ),
        )
        assertEquals(
            "evil.apk",
            DownloadPolicy.parseContentDispositionFileName(
                "attachment; filename*=UTF-8''..%2Fevil.apk",
            ),
        )
        assertNull(DownloadPolicy.parseContentDispositionFileName(null))
        assertNull(DownloadPolicy.parseContentDispositionFileName(""))
        assertNull(DownloadPolicy.parseContentDispositionFileName("attachment; filename=\"\""))
        assertEquals(
            "safe.apk",
            DownloadPolicy.parseContentDispositionFileName(
                "attachment; filename=\"safe.apk\"\r\nX-Evil: 1",
            ),
        )
    }
}
