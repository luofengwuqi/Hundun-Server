package com.hundun.server.android.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServiceSsoLoginTest {
    private val publicPolicy = SitePolicy.parse("https://hundun.fashion/", allowLocalHttp = false)
    private val lan = SitePolicy.parse("https://hundun.fashion/", false, "http://192.168.0.119:5578")
    private val code = "a".repeat(43)
    private val publicFilesAction = "https://files.hundun.fashion/_hundun/sso"
    private val lanFilesAction = "http://192.168.0.120:5579/_hundun/sso"
    private val magpieAction = "https://magpie.hundun.fashion/_hundun/sso"
    private val publicFilesCookie = "__Host-HUNDUN_FILES=${"b".repeat(43)}; Path=/; Max-Age=1800; " +
        "Secure; HttpOnly; SameSite=Strict"
    private val lanFilesCookie = "HUNDUN_FILES_LAN=${"b".repeat(43)}; Path=/; Max-Age=1800; HttpOnly; SameSite=Lax"
    private val magpieCookie = "HUNDUN_MAGPIE=${"b".repeat(43)}; Path=/; Max-Age=1800; Secure; HttpOnly; SameSite=Lax"

    @Test
    fun acceptsOnlyTheServiceSpecificGatewayAndExactAction() {
        val login = ServiceSsoLogin.parse(publicPolicy, "F2", publicFilesAction, code)

        assertEquals("https://files.hundun.fashion/", login?.landingUrl)
        val blocked = listOf(
            "http://files.hundun.fashion/_hundun/sso",
            "https://files.hundun.fashion:444/_hundun/sso",
            "https://files.hundun.fashion.evil.example/_hundun/sso",
            "https://hundun.fashion/_hundun/sso",
            "https://example.com/_hundun/sso",
            "https://user@files.hundun.fashion/_hundun/sso",
            "$publicFilesAction?next=/",
            "$publicFilesAction#x",
            "$publicFilesAction/",
            magpieAction,
        )
        blocked.forEach { action -> assertNull(action, ServiceSsoLogin.parse(publicPolicy, "F2", action, code)) }
        assertNull(ServiceSsoLogin.parse(publicPolicy, "F2", publicFilesAction, "short"))
        assertNull(ServiceSsoLogin.parse(publicPolicy, "F2", publicFilesAction, "$code!"))
        assertNull(ServiceSsoLogin.parse(publicPolicy, "A7", publicFilesAction, code))
        assertNull(ServiceSsoLogin.parse(publicPolicy, "A8", magpieAction, code))
    }

    @Test
    fun publicFileLoginRequiresASeeOtherWithAHostOnlyStrictCookie() {
        val login = requireNotNull(ServiceSsoLogin.parse(publicPolicy, "F2", publicFilesAction, code))

        assertEquals(publicFilesCookie, login.sessionCookie(303, "/", null, listOf(publicFilesCookie)))
        assertNull(login.sessionCookie(303, "//example.com/", null, listOf(publicFilesCookie)))
        assertNull(login.sessionCookie(200, null, "0; url=/", listOf(publicFilesCookie)))
        assertNull(login.sessionCookie(303, "/", null, listOf(lanFilesCookie)))
    }

    @Test
    fun lanFileLoginUsesOnlyAnApprovedGatewayAndRefreshesWithinTheSite() {
        assertNull(ServiceSsoLogin.parse(publicPolicy, "F2", lanFilesAction, code))
        assertNull(ServiceSsoLogin.parse(lan, "F2", lanFilesAction.replace(":5579", ":3426"), code))
        assertNull(ServiceSsoLogin.parse(lan, "F2", lanFilesAction.replace(".120", ".121"), code))
        val login = requireNotNull(ServiceSsoLogin.parse(lan, "F2", lanFilesAction, code))

        assertEquals("http://192.168.0.120:5579/", login.landingUrl)
        assertEquals(lanFilesCookie, login.sessionCookie(200, null, "0; url=/", listOf(lanFilesCookie)))
        assertNull(login.sessionCookie(200, null, "0; url=//example.com/", listOf(lanFilesCookie)))
        assertNull(login.sessionCookie(303, "/", null, listOf(lanFilesCookie)))
        assertNull(login.sessionCookie(200, null, "0; url=/", listOf("$lanFilesCookie; Secure")))
    }

    @Test
    fun lanPortalCanUseThePublicFileGatewayWhenNoLanEntryIsConfigured() {
        val login = requireNotNull(ServiceSsoLogin.parse(lan, "F2", publicFilesAction, code))

        assertEquals(publicFilesCookie, login.sessionCookie(200, null, "0; url=/", listOf(publicFilesCookie)))
        assertNull(login.sessionCookie(200, null, "0; url=/", listOf(lanFilesCookie)))
    }

    @Test
    fun magpieAcceptsItsOwnSecureLaxCookieWithoutAcceptingLanSso() {
        val login = requireNotNull(ServiceSsoLogin.parse(publicPolicy, "A7", magpieAction, code))

        assertEquals("https://magpie.hundun.fashion/", login.landingUrl)
        assertEquals(magpieCookie, login.sessionCookie(200, null, "0; url=/", listOf(magpieCookie)))
        assertNull(login.sessionCookie(200, null, "0; url=/", listOf(publicFilesCookie)))
        assertNull(ServiceSsoLogin.parse(lan, "A7", lanFilesAction, code))
        assertNull(ServiceSsoLogin.parse(lan, "A7", magpieAction, code))
    }

    @Test
    fun rejectsDuplicateInsecureOrMalformedSessionCookies() {
        val login = requireNotNull(ServiceSsoLogin.parse(publicPolicy, "F2", publicFilesAction, code))
        val rejected = listOf(
            publicFilesCookie.replace("; Secure", ""),
            publicFilesCookie.replace("; HttpOnly", ""),
            publicFilesCookie.replace("SameSite=Strict", "SameSite=Lax"),
            publicFilesCookie.replace("Max-Age=1800", "Max-Age=0"),
            publicFilesCookie.replace("Max-Age=1800", "Max-Age=invalid"),
            publicFilesCookie.replace("Path=/", "Path=/_hundun"),
            "$publicFilesCookie; Domain=files.hundun.fashion",
            "$publicFilesCookie; Path=/",
            "$publicFilesCookie\r\nX: y",
        )
        rejected.forEach { cookie -> assertNull(login.sessionCookie(303, "/", null, listOf(cookie))) }
        assertNull(login.sessionCookie(303, "/", null, listOf(publicFilesCookie, publicFilesCookie)))
        assertNull(login.sessionCookie(303, "/", null, listOf(publicFilesCookie, "__Host-HUNDUN_FILES=invalid")))
    }
}
