package com.hundun.server.android.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalAssetRoutesTest {
    private val routes = LocalAssetRoutes()

    @Test
    fun servesIndexForRootAndEmptyPath() {
        assertEquals("index.html", serveAsset("GET", true, "/"))
        assertEquals("index.html", serveAsset("GET", true, null))
        assertEquals("index.html", serveAsset("GET", true, ""))
    }

    @Test
    fun servesPackagedAssetsByExactPath() {
        assertEquals("assets/index-BWivzaPV.js", serveAsset("GET", true, "/assets/index-BWivzaPV.js", false))
        assertEquals("favicon.svg", serveAsset("GET", true, "/favicon.svg", false))
        assertEquals("logos/vue.svg", serveAsset("GET", true, "/logos/vue.svg", false))
        assertEquals(
            "assets/underverse-trailer.mp4",
            serveAsset("GET", true, "/assets/underverse-trailer.mp4", false),
        )
    }

    @Test
    fun fallsBackToIndexForSpaRoutes() {
        listOf(
            "/login",
            "/write",
            "/admin",
            "/admin/gateway",
            "/admin/host-monitor",
            "/services/files/help",
            "/services/project.files/help/",
        ).forEach { path ->
            assertEquals(path, "index.html", serveAsset("GET", true, path))
        }
    }

    @Test
    fun remotePrefixesAlwaysGoToNetwork() {
        listOf(
            "/api",
            "/api/me",
            "/uploads/picture.webp",
            "/admin/apps",
            "/admin/apps/netdata/v3/",
        ).forEach { path ->
            assertEquals(path, LocalAssetDecision.Network, routes.resolve("GET", true, path, true))
        }
    }

    @Test
    fun adminPanelsUsePackagedViewsAndLiveAccountData() {
        val panel = "assets/SoftwareActivationAdmin-test.js"
        assertEquals(panel, serveAsset("GET", true, "/$panel", false))
        assertEquals("index.html", serveAsset("GET", true, "/admin/host-monitor"))
        val codes = "/api/admin/software-activation-codes"
        listOf(
            "GET" to codes,
            "POST" to codes,
            "PATCH" to "$codes/42/status",
            "PATCH" to "/api/admin/users/42/services",
            "GET" to "/api/services/A6/entry",
            "GET" to "/api/admin/host-monitor",
        ).forEach { (method, path) ->
            assertEquals("$method $path", LocalAssetDecision.Network, routes.resolve(method, true, path, false))
        }
    }

    @Test
    fun unknownRoutesAndSubframeDocumentsGoToNetwork() {
        assertEquals(LocalAssetDecision.Network, routes.resolve("GET", true, "/other-service", true))
        assertEquals(LocalAssetDecision.Network, routes.resolve("GET", true, "/login", false))
        assertEquals(LocalAssetDecision.Network, routes.resolve("GET", true, "/index.html", false))
    }

    @Test
    fun nonMainOriginOrNonGetGoesToNetwork() {
        assertEquals(LocalAssetDecision.Network, routes.resolve("GET", false, "/", true))
        assertEquals(LocalAssetDecision.Network, routes.resolve("POST", true, "/login", true))
        assertEquals(LocalAssetDecision.Network, routes.resolve("HEAD", true, "/assets/app.js", false))
    }

    @Test
    fun rejectsUnsafePaths() {
        listOf(
            "../secret",
            "/..",
            "/a/../b",
            "/a//b",
            "/a/./b",
            "/a\\b",
            "/ white space",
            "relative/path",
        ).forEach { path ->
            assertEquals(path, LocalAssetDecision.Network, routes.resolve("GET", true, path, true))
        }
    }

    @Test
    fun mapsMimeTypesForPackagedExtensions() {
        assertEquals("text/html", routes.mimeTypeFor("index.html"))
        assertEquals("text/javascript", routes.mimeTypeFor("assets/index-1.js"))
        assertEquals("text/css", routes.mimeTypeFor("assets/index-1.css"))
        assertEquals("image/svg+xml", routes.mimeTypeFor("logos/vue.svg"))
        assertEquals("font/woff2", routes.mimeTypeFor("assets/f-1.woff2"))
        assertEquals("image/webp", routes.mimeTypeFor("assets/a.webp"))
        assertEquals("video/mp4", routes.mimeTypeFor("assets/trailer.mp4"))
        assertEquals("image/x-icon", routes.mimeTypeFor("favicon.ico"))
        assertNull(routes.mimeTypeFor("assets/file.unknown"))
    }

    @Test
    fun textMimesUseUtf8AndBinaryMimesHaveNoEncoding() {
        assertEquals("utf-8", routes.encodingFor("text/html"))
        assertEquals("utf-8", routes.encodingFor("text/javascript"))
        assertEquals("utf-8", routes.encodingFor("image/svg+xml"))
        assertEquals("utf-8", routes.encodingFor("application/json"))
        assertNull(routes.encodingFor("font/woff2"))
        assertNull(routes.encodingFor("video/mp4"))
        assertNull(routes.encodingFor("image/webp"))
    }

    private fun serveAsset(method: String, isMainOrigin: Boolean, path: String?, isMainFrame: Boolean = true): String {
        val decision = routes.resolve(method, isMainOrigin, path, isMainFrame)
        return (decision as LocalAssetDecision.Serve).assetName
    }
}
