package com.hundun.server.android.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI

class SitePolicyTest {
    @Test
    fun parsesAndNormalizesSiteOrigin() {
        val policy = SitePolicy.parse("https://HUNDUN.FASHION:443/", allowLocalHttp = false)

        assertEquals("https://hundun.fashion/", policy.siteOrigin)
        assertEquals("hundun.fashion", policy.displayHost)
        assertEquals("https://hundun.fashion/", policy.siteHomeUrl)

        val withoutSlash = SitePolicy.parse("https://hundun.fashion", allowLocalHttp = false)
        assertEquals("https://hundun.fashion/", withoutSlash.siteOrigin)
    }

    @Test
    fun debugLoopbackHttpIsAllowedOnlyWhenExplicitlyEnabled() {
        val debugPolicy = SitePolicy.parse("http://10.0.2.2:5577/", allowLocalHttp = true)
        assertEquals("http://10.0.2.2:5577/", debugPolicy.siteOrigin)

        assertThrows(IllegalArgumentException::class.java) {
            SitePolicy.parse("http://10.0.2.2:5577/", allowLocalHttp = false)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SitePolicy.parse("http://example.com/", allowLocalHttp = true)
        }
    }

    @Test
    fun lanPortalRequiresAnExactConfiguredSelection() {
        val publicOrigin = "https://hundun.fashion/"
        val wired = "http://192.168.0.119:5578"
        val wireless = "http://192.168.0.120:5578"
        val defaultPolicy = SitePolicy.parse(publicOrigin, allowLocalHttp = false)

        assertFalse(defaultPolicy.isLan)
        assertEquals(MainNavigationDecision.Block, defaultPolicy.routeFromMain("$wired/"))
        assertFalse(defaultPolicy.isAllowedExternalUrl("http://192.168.0.119:5579/"))
        assertEquals(publicOrigin, SitePolicy.parse(publicOrigin, false, "http://192.168.0.121:5578").siteHomeUrl)
        assertEquals(publicOrigin, SitePolicy.parse(publicOrigin, false, "$wired/api").siteHomeUrl)
        assertEquals("$wireless/", SitePolicy.parse(publicOrigin, false, wireless).siteHomeUrl)

        val lan = SitePolicy.parse(publicOrigin, false, wired)
        assertTrue(lan.isLan)
        assertEquals(MainNavigationDecision.Allow, lan.routeFromMain("$wired/admin"))
        assertEquals("$wired/api/services", lan.resolveSitePath("/api/services"))
        assertEquals(MainNavigationDecision.Block, lan.routeFromMain(publicOrigin))
        assertEquals(ExternalNavigationDecision.Block, lan.routeFromExternal("$wireless/"))
        assertEquals(ExternalNavigationDecision.Block, lan.routeFromExternal(publicOrigin))
    }

    @Test
    fun lanServicesAndDownloadsStayOnApprovedHosts() {
        val policy = SitePolicy.parse("https://hundun.fashion/", false, "http://192.168.0.119:5578")
        val service = "http://192.168.0.119:3426/"
        val files = "http://192.168.0.120:5579"

        assertEquals(MainNavigationDecision.OpenExternal(service), policy.routeFromMain(service))
        assertTrue(policy.isDownloadAllowed("$files/file.zip", fromMainWebView = false))
        assertFalse(policy.isDownloadAllowed("$files/file.zip", fromMainWebView = true))
        assertNull(policy.resolveDownloadRedirect(URI("$files/download"), service))
        assertEquals(MainNavigationDecision.Block, policy.routeFromMain("http://192.168.0.121:3426/"))
        assertEquals(ExternalNavigationDecision.Block, policy.routeFromExternal("http://example.com/"))
        assertEquals(ExternalNavigationDecision.Block, policy.routeFromExternal("http://127.0.0.1:3426/"))
        assertEquals(ExternalNavigationDecision.Block, policy.routeFromExternal("http://192.168.0.119@evil.example/"))
    }

    @Test
    fun rejectsInvalidSiteOrigins() {
        val invalid = listOf(
            "",
            " https://hundun.fashion/",
            "https://hundun.fashion/ ",
            "http://hundun.fashion/",
            "https://hundun.fashion/path",
            "https://user:pass@hundun.fashion/",
            "https://hundun.fashion/?a=1",
            "https://hundun.fashion/#part",
            "https://hundun.fashion:0/",
            "https://hundun.fashion\\@evil.example/",
            "https:///",
            "javascript:alert(1)",
        )
        invalid.forEach { origin ->
            assertThrows("should reject $origin", IllegalArgumentException::class.java) {
                SitePolicy.parse(origin, allowLocalHttp = true)
            }
        }
    }

    @Test
    fun routesMainNavigationByExactOrigin() {
        val policy = SitePolicy.parse("https://hundun.fashion/", allowLocalHttp = false)

        assertTrue(policy.routeFromMain("https://hundun.fashion/") is MainNavigationDecision.Allow)
        assertTrue(policy.routeFromMain("https://HUNDUN.FASHION:443/admin?x=1#top") is MainNavigationDecision.Allow)
        assertTrue(policy.routeFromMain("https://hundun.fashion/services/a/help") is MainNavigationDecision.Allow)

        val external = policy.routeFromMain("https://example.com:8443/app?x=1") as MainNavigationDecision.OpenExternal
        assertEquals("https://example.com:8443/app?x=1", external.url)
        assertTrue(policy.routeFromMain("https://hundun.fashion.evil.example/") is MainNavigationDecision.OpenExternal)
        assertTrue(policy.routeFromMain("https://hundun.fashion:8443/") is MainNavigationDecision.OpenExternal)
    }

    @Test
    fun blocksUnsafeMainNavigations() {
        val policy = SitePolicy.parse("https://hundun.fashion/", allowLocalHttp = false)
        val blocked = listOf(
            "http://hundun.fashion/",
            "http://example.com/",
            "file:///etc/passwd",
            "content://provider/item",
            "intent://scan/#Intent;scheme=zxing;end",
            "javascript:alert(1)",
            "data:text/html,hi",
            "mailto:test@example.com",
            "https://hundun.fashion@evil.example/",
            "https://evil.example\\@hundun.fashion/",
            "https://hundun.fashion/白 色",
            "about:blank",
        )
        blocked.forEach { url ->
            assertEquals(url, MainNavigationDecision.Block, policy.routeFromMain(url))
        }
    }

    @Test
    fun externalNavigationBlocksMainOriginAndUnsafeSchemes() {
        val policy = SitePolicy.parse("https://hundun.fashion/", allowLocalHttp = false)

        assertEquals(
            ExternalNavigationDecision.Allow,
            policy.routeFromExternal("https://example.com/path"),
        )
        assertEquals(
            ExternalNavigationDecision.Block,
            policy.routeFromExternal("https://hundun.fashion/"),
        )
        assertEquals(
            ExternalNavigationDecision.Block,
            policy.routeFromExternal("https://hundun.fashion/admin"),
        )
        assertEquals(
            ExternalNavigationDecision.Block,
            policy.routeFromExternal("http://example.com/"),
        )
        assertEquals(
            ExternalNavigationDecision.Block,
            policy.routeFromExternal("file:///sdcard/a.html"),
        )
        assertEquals(
            ExternalNavigationDecision.Block,
            policy.routeFromExternal("javascript:alert(1)"),
        )
    }

    @Test
    fun downloadPolicyKeepsMainAndExternalCredentialsSeparated() {
        val policy = SitePolicy.parse("https://hundun.fashion/", allowLocalHttp = false)

        assertTrue(policy.isDownloadAllowed("https://hundun.fashion/files/a.pdf", fromMainWebView = true))
        assertFalse(policy.isDownloadAllowed("https://example.com/files/a.pdf", fromMainWebView = true))
        assertFalse(policy.isDownloadAllowed("https://hundun.fashion/files/a.pdf", fromMainWebView = false))
        assertTrue(policy.isDownloadAllowed("https://example.com/files/a.pdf", fromMainWebView = false))
        assertFalse(policy.isDownloadAllowed("http://example.com/files/a.pdf", fromMainWebView = false))
        assertFalse(policy.isDownloadAllowed("https://user:pass@example.com/a.pdf", fromMainWebView = false))
        assertFalse(policy.isDownloadAllowed("https://example.com\\@hundun.fashion/a.pdf", fromMainWebView = false))
    }

    @Test
    fun debugLoopbackHttpDownloadsStayLimitedToLocalHosts() {
        val policy = SitePolicy.parse("http://10.0.2.2:18088/", allowLocalHttp = true)

        assertTrue(policy.isDownloadAllowed("http://10.0.2.2:18088/download/hello.txt", fromMainWebView = true))
        assertFalse(policy.isDownloadAllowed("http://example.com/download/hello.txt", fromMainWebView = true))
        assertTrue(policy.isDownloadAllowed("http://127.0.0.1:18089/file.bin", fromMainWebView = false))
        assertFalse(policy.isDownloadAllowed("http://10.0.2.2:18088/file.bin", fromMainWebView = false))
    }

    @Test
    fun downloadsFollowOnlySameOriginRedirects() {
        val policy = SitePolicy.parse("https://hundun.fashion/", allowLocalHttp = false)
        val start = URI("https://files.example.com/download/start")

        assertEquals(URI("https://files.example.com/download/file"), policy.resolveDownloadRedirect(start, "file"))
        assertEquals(URI("https://files.example.com/file"), policy.resolveDownloadRedirect(start, "/file"))
        assertNull(policy.resolveDownloadRedirect(start, "https://hundun.fashion/file"))
        assertNull(policy.resolveDownloadRedirect(start, "https://files.example.com:8443/file"))
        assertNull(policy.resolveDownloadRedirect(start, "//cdn.example.com/file"))
        assertNull(policy.resolveDownloadRedirect(start, "http://files.example.com/file"))
    }

    @Test
    fun resolvesOnlySafeSiteLocalPaths() {
        val policy = SitePolicy.parse("https://hundun.fashion/", allowLocalHttp = false)

        assertEquals("https://hundun.fashion/api/app/update", policy.resolveSitePath("/api/app/update"))
        assertEquals(
            "https://hundun.fashion/api/app/download/2",
            policy.resolveSitePath("/api/app/download/2"),
        )
        assertTrue(policy.resolveSitePath("//evil.example/a") == null)
        assertTrue(policy.resolveSitePath("https://evil.example/a") == null)
        assertTrue(policy.resolveSitePath("/api/../secret") == null)
        assertTrue(policy.resolveSitePath("/api/app/update?x=1") == null)
        assertTrue(policy.resolveSitePath("/api/app/update#part") == null)
        assertTrue(policy.resolveSitePath("/api/app\\update") == null)
        assertTrue(policy.resolveSitePath("/api/app update") == null)
    }

    @Test
    fun recognizesMainRootAndDisplaysHosts() {
        val policy = SitePolicy.parse("https://hundun.fashion/", allowLocalHttp = false)

        assertTrue(policy.isMainRootUrl("https://hundun.fashion/"))
        assertTrue(policy.isMainRootUrl("https://hundun.fashion/?tab=1#home"))
        assertFalse(policy.isMainRootUrl("https://hundun.fashion/admin"))
        assertFalse(policy.isMainRootUrl("https://example.com/"))
        assertEquals("example.com:8443", policy.displayHostFor("https://example.com:8443/path"))
        assertEquals("fallback", policy.displayHostFor("not a url", "fallback"))
        assertEquals("fallback", policy.displayHostFor(null, "fallback"))
    }
}
