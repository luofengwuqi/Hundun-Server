package com.hundun.server.android.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileBrowserLoginTest {
    private val policy = SitePolicy.parse("https://hundun.fashion/", allowLocalHttp = false)
    private val code = "a".repeat(43)
    private val action = "https://files.hundun.fashion/_hundun/sso"

    @Test
    fun parsesOnlyExactSsoEndpointAndCode() {
        val login = FileBrowserLogin.parse(policy, action, code)

        assertEquals("https://files.hundun.fashion/", login?.landingUrl)
        assertNull(FileBrowserLogin.parse(policy, action, "short"))
        assertNull(FileBrowserLogin.parse(policy, action, "$code!"))
        assertNull(FileBrowserLogin.parse(policy, "http://files.hundun.fashion/_hundun/sso", code))
        assertNull(FileBrowserLogin.parse(policy, "https://files.hundun.fashion/_hundun/sso?next=/", code))
        assertNull(FileBrowserLogin.parse(policy, "https://files.hundun.fashion/_hundun/sso#x", code))
        assertNull(FileBrowserLogin.parse(policy, "https://files.hundun.fashion/_hundun/sso/", code))
        assertNull(FileBrowserLogin.parse(policy, "https://files.hundun.fashion/other", code))
        assertNull(FileBrowserLogin.parse(policy, "https://hundun.fashion/_hundun/sso", code))
    }

    @Test
    fun acceptsCompleteHostOnlySessionCookie() {
        val cookie = "__Host-HUNDUN_FILES=${"b".repeat(43)}; Path=/; Max-Age=1800; " +
            "Expires=Thu, 24 Dec 2026 08:00:00 GMT; Secure; HttpOnly; SameSite=Strict"

        assertEquals(cookie, FileBrowserLogin.parseSessionCookie(listOf(cookie)))
    }

    @Test
    fun rejectsIncompleteOrAmbiguousSessionCookies() {
        val base = "__Host-HUNDUN_FILES=${"b".repeat(43)}"
        val rejected = listOf(
            "",
            "$base; Path=/",
            "$base; Path=/; Secure; HttpOnly",
            "$base; Path=/; Secure; HttpOnly; SameSite=Lax",
            "$base; Path=/; Domain=files.hundun.fashion; Secure; HttpOnly; SameSite=Strict",
            "$base; Path=/; Max-Age=0; Secure; HttpOnly; SameSite=Strict",
            "__Host-HUNDUN_FILES=short; Path=/; Secure; HttpOnly; SameSite=Strict",
            "$base; Path=/; Secure; HttpOnly; SameSite=Strict\r\nX: y",
        )
        rejected.forEach { raw ->
            assertNull(raw, FileBrowserLogin.parseSessionCookie(listOf(raw)))
        }

        val cookie = "$base; Path=/; Secure; HttpOnly; SameSite=Strict"
        assertNull(FileBrowserLogin.parseSessionCookie(listOf(cookie, cookie)))
    }
}
