package com.hundun.server.android

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.provider.Settings
import android.text.format.Formatter
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.hundun.server.android.browser.BackAction
import com.hundun.server.android.browser.BackController
import com.hundun.server.android.browser.ExternalNavigationDecision
import com.hundun.server.android.browser.LocalSiteAssets
import com.hundun.server.android.browser.MainNavigationDecision
import com.hundun.server.android.browser.ServiceSsoLogin
import com.hundun.server.android.browser.SitePolicy
import com.hundun.server.android.files.DownloadPolicy
import com.hundun.server.android.files.FileChooserHandler
import com.hundun.server.android.files.SiteFileDownloader
import com.hundun.server.android.update.ApkVerifier
import com.hundun.server.android.update.PrepareResult
import com.hundun.server.android.update.UpdateCheckResult
import com.hundun.server.android.update.UpdateClient
import com.hundun.server.android.update.UpdateDecision
import com.hundun.server.android.update.UpdateDownload
import com.hundun.server.android.update.UpdateDownloadPolicy
import com.hundun.server.android.update.UpdateError
import com.hundun.server.android.update.UpdateManifest
import com.hundun.server.android.update.UpdatePackagePreparer
import com.hundun.server.android.update.UpdateProvider
import com.hundun.server.android.update.UpdateRules
import java.io.File
import java.net.URI
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private lateinit var root: FrameLayout
    private lateinit var browserPane: LinearLayout
    private lateinit var externalBar: FrameLayout
    private lateinit var externalHomeButton: ImageButton
    private lateinit var externalTitle: TextView
    private lateinit var externalDomain: TextView
    private lateinit var externalRefreshButton: ImageButton
    private lateinit var externalCloseButton: ImageButton
    private lateinit var externalProgress: ProgressBar
    private lateinit var webViewContainer: FrameLayout
    private lateinit var mainProgress: ProgressBar
    private lateinit var mainLoadingOverlay: LinearLayout
    private lateinit var externalLoadingOverlay: LinearLayout
    private lateinit var externalLoadingLabel: TextView
    private lateinit var errorOverlay: LinearLayout
    private lateinit var errorTitle: TextView
    private lateinit var errorDetail: TextView
    private lateinit var errorRetryButton: Button
    private lateinit var errorHomeButton: Button
    private lateinit var drawerLayer: FrameLayout
    private lateinit var drawerScrim: View
    private lateinit var drawerPanel: LinearLayout
    private lateinit var drawerCloseButton: ImageButton
    private lateinit var tabList: LinearLayout
    private lateinit var connectionRouteButton: Button
    private lateinit var refreshMainButton: Button
    private lateinit var switchSiteSourceButton: Button
    private lateinit var checkUpdateButton: Button
    private lateinit var versionLabel: TextView
    private lateinit var drawerHandle: FrameLayout

    private lateinit var sitePolicy: SitePolicy
    private lateinit var updateClient: UpdateClient
    private lateinit var fileChooser: FileChooserHandler
    private lateinit var mainWebView: WebView
    private var localSiteAssets: LocalSiteAssets? = null

    @Volatile
    private var preferBundledSite = true

    private val externalTabs = mutableListOf<ExternalTab>()
    private val mainPopups = mutableListOf<PendingPopup>()
    private val drawerRowViews = mutableMapOf<Long, DrawerRowViews>()
    private val backController = BackController()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val updateExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val siteDownloadExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val serviceLoginExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var activeExternalTabId: Long? = null
    private val profileSessionId = UUID.randomUUID().toString()
    private var nextExternalTabId = 1L
    private var multiProfileSupported = false
    private var lifecycleResumed = false
    private var activityDestroyed = false
    private var drawerOpen = false
    private var drawerHandlePosition = DEFAULT_DRAWER_HANDLE_POSITION
    private var siteDownloadInFlight = false
    private var serviceLoginInFlight = false

    private var currentMainUrl = ""
    private var mainLoaded = false
    private var mainLoading = false
    private var mainFailedUrl: String? = null
    private var mainErrorTitle: String? = null
    private var mainErrorDetail: String? = null

    private var updateCheckInFlight = false
    private var updateCheckGeneration = 0L
    private var downloadInFlight = false
    private var activeDownloadSession: DownloadSession? = null
    private var deferredDownload: UpdateDownload? = null
    private var knownRequiredDownload: UpdateDownload? = null
    private var updateDialog: AlertDialog? = null
    private var infoDialog: AlertDialog? = null
    private var connectionDialog: AlertDialog? = null
    private var permissionDialog: AlertDialog? = null
    private var isolationDialog: AlertDialog? = null
    private var pendingInstall: PendingInstall? = null
    private var awaitingInstallerReturn = false
    private var fatalView: View? = null

    private val unknownSourcesLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val pending = pendingInstall ?: return@registerForActivityResult
            if (canRequestPackageInstalls()) {
                launchSystemInstaller(pending)
            } else {
                showInstallPermissionDialog(pending)
            }
        }

    private val mainWebViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            if (view !== mainWebView || request == null || !request.isForMainFrame) return false
            val target = request.url.toString()
            return when (val decision = sitePolicy.routeFromMain(target)) {
                MainNavigationDecision.Allow -> false
                is MainNavigationDecision.OpenExternal -> {
                    openExternalTab(decision.url)
                    true
                }
                MainNavigationDecision.Block -> {
                    showNotice(blockedNoticeFor(target))
                    true
                }
            }
        }

        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?,
        ): WebResourceResponse? {
            if (view !== mainWebView || request == null) return null
            return if (preferBundledSite) localSiteAssets?.intercept(request) else null
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (view !== mainWebView || url == null) return
            if (!sitePolicy.isMainOrigin(url)) {
                view.stopLoading()
                if (sitePolicy.isAllowedExternalUrl(url)) {
                    openExternalTab(url)
                } else {
                    showNotice(blockedNoticeFor(url))
                }
                return
            }
            currentMainUrl = url
            mainLoading = true
            mainFailedUrl = null
            mainErrorTitle = null
            mainErrorDetail = null
            renderForeground()
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            if (view !== mainWebView) return
            if (mainLoading && mainErrorTitle == null && url != null && sitePolicy.isMainOrigin(url)) {
                mainLoaded = true
                mainLoading = false
            } else if (mainErrorTitle != null) {
                mainLoading = false
            }
            if (activeExternalTabId == null) {
                mainProgress.visibility = View.GONE
            }
            renderForeground()
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            if (view !== mainWebView || url == null) return
            if (sitePolicy.isMainOrigin(url)) {
                currentMainUrl = url
            }
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
        ) {
            if (view !== mainWebView || request == null || !request.isForMainFrame) return
            val failedUrl = request.url.toString()
            if (failedUrl == ABOUT_BLANK) return
            mainLoading = false
            mainFailedUrl = failedUrl
            if (mainErrorTitle == null) {
                mainErrorTitle = getString(R.string.error_main_title)
                mainErrorDetail = loadErrorDetail(error?.errorCode ?: WebViewClient.ERROR_UNKNOWN)
            }
            renderForeground()
        }

        override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest?,
            errorResponse: WebResourceResponse?,
        ) {
            if (view !== mainWebView || request == null || !request.isForMainFrame) return
            val statusCode = errorResponse?.statusCode ?: return
            if (statusCode < 400) return
            mainLoading = false
            mainFailedUrl = request.url.toString()
            if (mainErrorTitle == null) {
                mainErrorTitle = getString(R.string.error_main_title)
                mainErrorDetail = getString(R.string.load_error_http, statusCode)
            }
            renderForeground()
        }

        override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
            handler?.cancel()
            if (view !== mainWebView) return
            val errorHost = sitePolicy.displayHostFor(error?.url, "")
            if (errorHost.isBlank() || errorHost == sitePolicy.displayHost || !mainLoaded) {
                mainLoading = false
                mainFailedUrl = error?.url?.takeIf { sitePolicy.isMainOrigin(it) } ?: currentMainUrl
                mainErrorTitle = getString(R.string.error_main_title)
                mainErrorDetail = getString(R.string.load_error_ssl)
                renderForeground()
            }
        }

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
            if (view === mainWebView) {
                mainHandler.post { recoverMainAfterRendererGone() }
            }
            return true
        }
    }

    private val mainWebChromeClient = object : WebChromeClient() {
        override fun onCreateWindow(
            view: WebView?,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?,
        ): Boolean {
            if (view !== mainWebView) return false
            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
            val popup = createPopup(null, mainPopups) { _, url ->
                handleMainPopupTarget(url)
            } ?: return false
            return try {
                transport.webView = popup.webView
                resultMsg.sendToTarget()
                true
            } catch (_: Exception) {
                destroyPopup(popup.session, mainPopups)
                false
            }
        }

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            if (view !== mainWebView) return
            if (activeExternalTabId == null && mainLoaded && mainLoading) {
                mainProgress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            } else if (activeExternalTabId == null) {
                mainProgress.visibility = View.GONE
            }
        }

        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: WebChromeClient.FileChooserParams?,
        ): Boolean {
            return handleShowFileChooser(filePathCallback, fileChooserParams)
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            request?.deny()
        }

        override fun onGeolocationPermissionsShowPrompt(
            origin: String?,
            callback: GeolocationPermissions.Callback?,
        ) {
            callback?.invoke(origin, false, false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        configureSystemBarsAndInsets()
        setupDrawer()
        setupListeners()
        updateDrawerWidth()
        versionLabel.text = getString(R.string.version_format, BuildConfig.VERSION_NAME)

        fileChooser = FileChooserHandler(this)
        restoreState(savedInstanceState)

        val policy = try {
            SitePolicy.parse(
                BuildConfig.SITE_ORIGIN,
                allowLocalHttp = BuildConfig.DEBUG,
                preferredLanOrigin = getPreferences(MODE_PRIVATE).getString(KEY_CONNECTION_ROUTE, null),
            )
        } catch (_: Exception) {
            null
        }
        if (policy == null) {
            showFatalError(getString(R.string.fatal_site_config))
            return
        }
        sitePolicy = policy
        connectionRouteButton.setText(if (policy.isLan) R.string.connection_route_lan else R.string.connection_route_public)
        updateClient = UpdateClient(appUserAgent())
        if (policy.isLan || !BuildConfig.DEBUG || policy.mainOrigin.scheme == "https") {
            localSiteAssets = LocalSiteAssets(this, sitePolicy)
        }
        if (localSiteAssets?.available == true) {
            switchSiteSourceButton.visibility = View.VISIBLE
        }
        currentMainUrl = sitePolicy.siteHomeUrl

        val webView = createMainWebView()
        if (webView == null) {
            showFatalError(getString(R.string.fatal_webview))
            return
        }
        WebView.setWebContentsDebuggingEnabled(false)
        mainWebView = webView
        multiProfileSupported = runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        }.getOrDefault(false)
        cleanupStaleProfiles()
        setupBackDispatcher()
        updateCheckButtonState()

        showMain()
        loadMainUrl(sitePolicy.siteHomeUrl)
        checkForUpdates(manual = false)
    }

    override fun onResume() {
        super.onResume()
        lifecycleResumed = true
        if (fatalView == null) {
            resumeActiveWebView()
        }
        if (awaitingInstallerReturn) {
            awaitingInstallerReturn = false
            val required = knownRequiredDownload
            if (required != null && BuildConfig.VERSION_CODE < required.manifest.minSupportedVersionCode) {
                mainHandler.postDelayed({
                    if (!activityDestroyed && lifecycleResumed && !downloadInFlight && !updateCheckInFlight) {
                        showUpdateDialog(required, required = true)
                    }
                }, 300L)
            } else {
                showNotice(R.string.update_installer_return)
            }
        }
        val deferred = deferredDownload
        if (deferred != null) {
            deferredDownload = null
            handleUpdateDownload(deferred, manual = false)
        }
    }

    override fun onPause() {
        lifecycleResumed = false
        if (::mainWebView.isInitialized) {
            mainWebView.onPause()
        }
        externalTabs.forEach { tab ->
            if (!tab.closed) tab.webView.onPause()
        }
        super.onPause()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        updateDrawerWidth()
        ViewCompat.requestApplyInsets(root)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_AWAITING_INSTALLER, awaitingInstallerReturn)
        pendingInstall?.let { pending ->
            outState.putString(KEY_PENDING_APK, pending.file.absolutePath)
            outState.putBoolean(KEY_PENDING_REQUIRED, pending.required)
            saveDownload(outState, KEY_PENDING_PREFIX, pending.download)
        }
        knownRequiredDownload?.let { saveDownload(outState, KEY_REQUIRED_PREFIX, it) }
    }

    override fun onDestroy() {
        activityDestroyed = true
        updateCheckGeneration++
        dismissAllDialogs()
        connectionDialog?.dismiss()
        activeDownloadSession?.let { session ->
            session.cancelled.set(true)
            session.preparer?.cancelActive()
        }
        activeDownloadSession = null
        updateExecutor.shutdownNow()
        siteDownloadExecutor.shutdownNow()
        serviceLoginExecutor.shutdownNow()
        mainHandler.removeCallbacksAndMessages(null)
        if (::fileChooser.isInitialized) {
            fileChooser.cancelPending()
        }
        destroyPopups(mainPopups)
        mainPopups.clear()
        externalTabs.toList().forEach { tab ->
            tab.closed = true
            destroyPopups(tab.popups)
            tab.popups.clear()
            removeAndDestroyWebView(tab.webView)
            deleteProfileBestEffort(tab.profileName, allowRetry = true)
        }
        externalTabs.clear()
        if (::mainWebView.isInitialized) {
            removeAndDestroyWebView(mainWebView)
        }
        super.onDestroy()
    }

    private fun bindViews() {
        root = findViewById(R.id.root)
        browserPane = findViewById(R.id.browserPane)
        externalBar = findViewById(R.id.externalBar)
        externalHomeButton = findViewById(R.id.externalHomeButton)
        externalTitle = findViewById(R.id.externalTitle)
        externalDomain = findViewById(R.id.externalDomain)
        externalRefreshButton = findViewById(R.id.externalRefreshButton)
        externalCloseButton = findViewById(R.id.externalCloseButton)
        externalProgress = findViewById(R.id.externalProgress)
        webViewContainer = findViewById(R.id.webViewContainer)
        mainProgress = findViewById(R.id.mainProgress)
        mainLoadingOverlay = findViewById(R.id.mainLoadingOverlay)
        externalLoadingOverlay = findViewById(R.id.externalLoadingOverlay)
        externalLoadingLabel = findViewById(R.id.externalLoadingLabel)
        errorOverlay = findViewById(R.id.errorOverlay)
        errorTitle = findViewById(R.id.errorTitle)
        errorDetail = findViewById(R.id.errorDetail)
        errorRetryButton = findViewById(R.id.errorRetryButton)
        errorHomeButton = findViewById(R.id.errorHomeButton)
        drawerLayer = findViewById(R.id.drawerLayer)
        drawerScrim = findViewById(R.id.drawerScrim)
        drawerPanel = findViewById(R.id.drawerPanel)
        drawerCloseButton = findViewById(R.id.drawerCloseButton)
        tabList = findViewById(R.id.tabList)
        connectionRouteButton = findViewById(R.id.connectionRouteButton)
        refreshMainButton = findViewById(R.id.refreshMainButton)
        switchSiteSourceButton = findViewById(R.id.switchSiteSourceButton)
        checkUpdateButton = findViewById(R.id.checkUpdateButton)
        versionLabel = findViewById(R.id.versionLabel)
        drawerHandle = findViewById(R.id.drawerHandle)
    }

    private fun configureSystemBarsAndInsets() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun setupDrawer() {
        drawerHandle.setOnClickListener {
            if (drawerOpen) closeDrawer() else openDrawer()
        }
        setupDrawerHandleDrag()
        drawerScrim.setOnClickListener { closeDrawer() }
        drawerCloseButton.setOnClickListener { closeDrawer() }
        drawerPanel.setOnClickListener { }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDrawerHandleDrag() {
        val preferences = getPreferences(MODE_PRIVATE)
        drawerHandlePosition = preferences
            .getFloat(KEY_DRAWER_HANDLE_POSITION, DEFAULT_DRAWER_HANDLE_POSITION)
            .coerceIn(0f, 1f)
        root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            positionDrawerHandle()
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0f
        var startY = 0f
        var startHandleTop = 0f
        var tracking = false
        var dragging = false
        drawerHandle.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    startHandleTop = view.y
                    tracking = true
                    dragging = false
                    view.isPressed = true
                }
                MotionEvent.ACTION_MOVE -> if (tracking) {
                    val distanceX = abs(event.rawX - startX)
                    val offsetY = event.rawY - startY
                    val distanceY = abs(offsetY)
                    if (distanceX > touchSlop || distanceY > touchSlop) view.isPressed = false
                    if (distanceY > touchSlop && distanceY > distanceX) dragging = true

                    val travel = drawerHandleTravel()
                    if (dragging && travel > 0) {
                        drawerHandlePosition = ((startHandleTop + offsetY - root.paddingTop) / travel).coerceIn(0f, 1f)
                        positionDrawerHandle()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                    val tapped = event.actionMasked == MotionEvent.ACTION_UP && view.isPressed &&
                        abs(event.rawX - startX) <= touchSlop && abs(event.rawY - startY) <= touchSlop
                    if (dragging) {
                        preferences.edit { putFloat(KEY_DRAWER_HANDLE_POSITION, drawerHandlePosition) }
                    }
                    tracking = false
                    dragging = false
                    view.isPressed = false
                    if (tapped) view.performClick()
                }
            }
            true
        }
    }

    private fun drawerHandleTravel(): Int {
        return (root.height - root.paddingTop - root.paddingBottom - drawerHandle.height).coerceAtLeast(0)
    }

    private fun positionDrawerHandle() {
        val top = root.paddingTop + drawerHandlePosition * drawerHandleTravel()
        drawerHandle.translationY = top - drawerHandle.top
    }

    private fun setupListeners() {
        externalHomeButton.setOnClickListener { showMain() }
        externalRefreshButton.setOnClickListener {
            activeExternalTab()?.let { refreshExternalTab(it) }
        }
        externalCloseButton.setOnClickListener {
            activeExternalTab()?.let { closeExternalTab(it) }
        }
        errorRetryButton.setOnClickListener { retryCurrentPage() }
        errorHomeButton.setOnClickListener { showMain() }
        connectionRouteButton.setOnClickListener { showConnectionRoutes() }
        refreshMainButton.setOnClickListener { refreshMainPage() }
        switchSiteSourceButton.setOnClickListener {
            preferBundledSite = !preferBundledSite
            switchSiteSourceButton.setText(
                if (preferBundledSite) R.string.load_online_site else R.string.load_bundled_site,
            )
            refreshMainPage()
        }
        checkUpdateButton.setOnClickListener { checkForUpdates(manual = true) }
    }

    private fun showConnectionRoutes() {
        if (!::sitePolicy.isInitialized) return
        val lanOrigins = SitePolicy.LAN_SITE_ORIGINS
        val labels = listOf(getString(R.string.connection_option_public)) + lanOrigins.map { origin ->
            getString(R.string.connection_option_lan, origin.authority)
        }
        val current = lanOrigins.indexOf(sitePolicy.mainOrigin) + 1
        var selected = current
        connectionDialog?.dismiss()
        connectionDialog = AlertDialog.Builder(this)
            .setTitle(R.string.connection_route_title)
            .setSingleChoiceItems(labels.toTypedArray(), current) { _, index -> selected = index }
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.connection_apply) { _, _ ->
                if (selected == current) return@setPositiveButton
                val origin = lanOrigins.getOrNull(selected - 1)?.formatted
                if (origin == null) {
                    switchConnectionRoute(null)
                } else {
                    connectionDialog = AlertDialog.Builder(this)
                        .setTitle(R.string.connection_lan_confirm_title)
                        .setMessage(R.string.connection_lan_confirm_message)
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(R.string.connection_apply) { _, _ -> switchConnectionRoute(origin) }
                        .show()
                }
            }
            .show()
    }

    private fun switchConnectionRoute(origin: String?) {
        getPreferences(MODE_PRIVATE).edit { putString(KEY_CONNECTION_ROUTE, origin) }
        recreate()
    }

    private fun setupBackDispatcher() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleBack()
            }
        })
    }

    private fun handleBack() {
        val action = backController.decide(
            nowMs = SystemClock.uptimeMillis(),
            drawerOpen = drawerOpen,
            externalActive = activeExternalTabId != null,
            mainCanGoBack = ::mainWebView.isInitialized && mainWebView.canGoBack(),
            mainAtRoot = sitePolicy.isMainRootUrl(currentMainUrl),
        )
        when (action) {
            BackAction.CLOSE_DRAWER -> closeDrawer()
            BackAction.RETURN_TO_MAIN -> showMain()
            BackAction.NAVIGATE_MAIN_BACK -> {
                if (::mainWebView.isInitialized && mainWebView.canGoBack()) mainWebView.goBack()
            }
            BackAction.NAVIGATE_MAIN_ROOT -> {
                showMain()
                loadMainUrl(sitePolicy.siteHomeUrl)
            }
            BackAction.PROMPT_EXIT -> showNotice(R.string.notice_force_stop)
            BackAction.EXIT -> exitApp()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    private fun configureWebSettings(webView: WebView) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = false
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
            safeBrowsingEnabled = true
            setGeolocationEnabled(false)
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, false)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    private fun configurePopupSettings(webView: WebView) {
        webView.setBackgroundColor(ContextCompat.getColor(this, R.color.hundun_bg))
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mediaPlaybackRequiresUserGesture = true
            safeBrowsingEnabled = true
            setGeolocationEnabled(false)
        }
    }

    private fun createMainWebView(): WebView? {
        val webView = try {
            WebView(this)
        } catch (_: Exception) {
            return null
        }
        webView.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        webView.setBackgroundColor(ContextCompat.getColor(this, R.color.hundun_bg))
        configureWebSettings(webView)
        runCatching { CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false) }
        configureServiceLogin(webView, "HundunServiceLogin")
        configureServiceLogin(webView, "HundunFileBrowser", "F2")
        webView.webViewClient = mainWebViewClient
        webView.webChromeClient = mainWebChromeClient
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            handleDownload(webView, url, userAgent, contentDisposition, mimeType)
        }
        webViewContainer.addView(webView)
        return webView
    }

    private fun configureServiceLogin(webView: WebView, bridgeName: String, fixedService: String? = null) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return
        WebViewCompat.addWebMessageListener(
            webView,
            bridgeName,
            setOf(sitePolicy.mainOrigin.formatted),
        ) { view, message, sourceOrigin, isMainFrame, _ ->
            if (activityDestroyed || view !== mainWebView || !isMainFrame ||
                !sitePolicy.isMainOrigin(sourceOrigin.toString()) ||
                !sitePolicy.isMainRootUrl(view.url) || activeExternalTabId != null
            ) return@addWebMessageListener
            if (!multiProfileSupported) {
                showIsolationUnavailableDialog()
                return@addWebMessageListener
            }
            if (serviceLoginInFlight) return@addWebMessageListener
            val data = message.data?.takeIf { it.length in 1..2048 } ?: return@addWebMessageListener
            val login = runCatching {
                val payload = JSONObject(data)
                ServiceSsoLogin.parse(
                    sitePolicy,
                    fixedService ?: payload.getString("service"),
                    payload.getString("action"),
                    payload.getString("code"),
                )
            }.getOrNull()
            if (login == null) {
                showNotice(R.string.notice_service_login_failed)
                return@addWebMessageListener
            }
            serviceLoginInFlight = true
            showNotice(R.string.notice_service_login_pending)
            serviceLoginExecutor.execute {
                val cookie = runCatching { login.redeem() }.getOrNull()
                runOnMain {
                    serviceLoginInFlight = false
                    if (view !== mainWebView || !sitePolicy.isMainRootUrl(view.url) ||
                        activeExternalTabId != null
                    ) return@runOnMain
                    if (cookie == null) {
                        showNotice(R.string.notice_service_login_failed)
                    } else {
                        openExternalTab(login.landingUrl, cookie)
                    }
                }
            }
        }
    }

    private fun openExternalTab(rawUrl: String, sessionCookie: String? = null) {
        if (fatalView != null) return
        if (!sitePolicy.isAllowedExternalUrl(rawUrl)) {
            showNotice(blockedNoticeFor(rawUrl))
            return
        }
        if (!multiProfileSupported) {
            showIsolationUnavailableDialog()
            return
        }
        val normalizedUrl = try {
            URI(rawUrl).toASCIIString()
        } catch (_: Exception) {
            showNotice(R.string.notice_page_guard)
            return
        }
        val id = nextExternalTabId++
        val profileName = "$PROFILE_PREFIX$profileSessionId-$id"
        val webView = try {
            WebView(this)
        } catch (_: Exception) {
            showNotice(R.string.fatal_webview)
            return
        }
        try {
            WebViewCompat.setProfile(webView, profileName)
        } catch (_: Exception) {
            removeAndDestroyWebView(webView)
            showIsolationUnavailableDialog()
            return
        }
        webView.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        webView.visibility = View.GONE
        webView.setBackgroundColor(ContextCompat.getColor(this, R.color.hundun_bg))
        configureWebSettings(webView)
        val cookieManager = try {
            WebViewCompat.getProfile(webView).cookieManager.also {
                it.setAcceptThirdPartyCookies(webView, false)
            }
        } catch (_: Exception) {
            removeAndDestroyWebView(webView)
            showIsolationUnavailableDialog()
            return
        }
        val host = sitePolicy.displayHostFor(normalizedUrl, getString(R.string.tab_external_fallback))
        val tab = ExternalTab(
            id = id,
            profileName = profileName,
            webView = webView,
            cookieManager = cookieManager,
            initialUrl = normalizedUrl,
            initialHost = host,
        )
        externalTabs += tab
        webView.webViewClient = createExternalWebViewClient(tab)
        webView.webChromeClient = createExternalWebChromeClient(tab)
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            handleDownload(webView, url, userAgent, contentDisposition, mimeType)
        }
        webViewContainer.addView(webView)
        if (sessionCookie == null) {
            showExternalTab(tab)
            webView.loadUrl(normalizedUrl)
        } else {
            cookieManager.setCookie(normalizedUrl, sessionCookie) { accepted ->
                if (tab.closed || activityDestroyed) return@setCookie
                if (accepted) {
                    showExternalTab(tab)
                    webView.loadUrl(normalizedUrl)
                } else {
                    closeExternalTab(tab)
                    showNotice(R.string.notice_service_login_failed)
                }
            }
        }
    }

    private fun createExternalWebViewClient(tab: ExternalTab): WebViewClient {
        return object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                if (view !== tab.webView || request == null || !request.isForMainFrame) return false
                val target = request.url.toString()
                return when (sitePolicy.routeFromExternal(target)) {
                    ExternalNavigationDecision.Allow -> false
                    ExternalNavigationDecision.Block -> {
                        showNotice(
                            if (sitePolicy.isMainOrigin(target)) {
                                R.string.notice_external_main_blocked
                            } else {
                                R.string.notice_https_only
                            },
                        )
                        true
                    }
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (tab.closed || view !== tab.webView || url == null) return
                if (!sitePolicy.isAllowedExternalUrl(url)) {
                    view.stopLoading()
                    showNotice(
                        if (sitePolicy.isMainOrigin(url)) {
                            R.string.notice_external_main_blocked
                        } else {
                            R.string.notice_https_only
                        },
                    )
                    if (!tab.hasLoadedOnce) {
                        tab.loading = false
                        tab.errorTitle = getString(R.string.error_external_title)
                        tab.errorDetail = getString(
                            if (sitePolicy.isMainOrigin(url)) {
                                R.string.notice_external_main_blocked
                            } else {
                                R.string.notice_https_only
                            },
                        )
                        tab.failedUrl = null
                        notifyExternalTabChanged(tab)
                    }
                    return
                }
                tab.currentUrl = url
                tab.loading = true
                tab.progress = 0
                tab.errorTitle = null
                tab.errorDetail = null
                tab.failedUrl = null
                notifyExternalTabChanged(tab)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (tab.closed || view !== tab.webView) return
                tab.loading = false
                tab.progress = 100
                tab.hasLoadedOnce = true
                notifyExternalTabChanged(tab)
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                if (tab.closed || view !== tab.webView || url == null) return
                if (sitePolicy.isAllowedExternalUrl(url) && url != tab.currentUrl) {
                    tab.currentUrl = url
                    notifyExternalTabChanged(tab)
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (tab.closed || view !== tab.webView || request == null || !request.isForMainFrame) return
                if (tab.errorTitle != null) return
                tab.loading = false
                tab.progress = 0
                tab.errorTitle = getString(R.string.error_external_title)
                tab.errorDetail = loadErrorDetail(error?.errorCode ?: WebViewClient.ERROR_UNKNOWN)
                tab.failedUrl = request.url.toString()
                notifyExternalTabChanged(tab)
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?,
            ) {
                if (tab.closed || view !== tab.webView || request == null || !request.isForMainFrame) return
                val statusCode = errorResponse?.statusCode ?: return
                if (statusCode < 400 || tab.errorTitle != null) return
                tab.loading = false
                tab.progress = 0
                tab.errorTitle = getString(R.string.error_external_title)
                tab.errorDetail = getString(R.string.load_error_http, statusCode)
                tab.failedUrl = request.url.toString()
                notifyExternalTabChanged(tab)
            }

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                handler?.cancel()
                if (tab.closed || view !== tab.webView) return
                val errorHost = sitePolicy.displayHostFor(error?.url, "")
                val tabHost = sitePolicy.displayHostFor(tab.currentUrl, tab.initialHost)
                if (errorHost.isBlank() || errorHost == tabHost || !tab.hasLoadedOnce) {
                    tab.loading = false
                    tab.progress = 0
                    tab.errorTitle = getString(R.string.error_external_title)
                    tab.errorDetail = getString(R.string.load_error_ssl)
                    tab.failedUrl = tab.currentUrl
                    notifyExternalTabChanged(tab)
                }
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                if (view === tab.webView) {
                    mainHandler.post { handleExternalRendererGone(tab) }
                }
                return true
            }
        }
    }

    private fun createExternalWebChromeClient(tab: ExternalTab): WebChromeClient {
        return object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (tab.closed || view !== tab.webView) return
                tab.progress = newProgress.coerceIn(0, 100)
                if (activeExternalTabId == tab.id) {
                    updateExternalBarProgress(tab)
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (tab.closed || view !== tab.webView) return
                val cleaned = title.orEmpty().replace(Regex("\\s+"), " ").trim().take(100)
                if (cleaned != tab.title) {
                    tab.title = cleaned
                    notifyExternalTabChanged(tab)
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?,
            ): Boolean {
                if (tab.closed || view !== tab.webView) return false
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val popup = createPopup(tab.profileName, tab.popups) { _, url ->
                    handleExternalPopupTarget(tab, url)
                } ?: return false
                return try {
                    transport.webView = popup.webView
                    resultMsg.sendToTarget()
                    true
                } catch (_: Exception) {
                    destroyPopup(popup.session, tab.popups)
                    false
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: WebChromeClient.FileChooserParams?,
            ): Boolean {
                return handleShowFileChooser(filePathCallback, fileChooserParams)
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.deny()
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?,
            ) {
                callback?.invoke(origin, false, false)
            }
        }
    }

    private fun createPopup(
        profileName: String?,
        ownerPopups: MutableList<PendingPopup>,
        onTarget: (PendingPopup, String) -> Unit,
    ): PopupHandle? {
        val popup = try {
            WebView(this)
        } catch (_: Exception) {
            return null
        }
        if (profileName != null) {
            try {
                WebViewCompat.setProfile(popup, profileName)
            } catch (_: Exception) {
                popup.destroy()
                return null
            }
        }
        configurePopupSettings(popup)
        runCatching {
            if (profileName == null) {
                CookieManager.getInstance().setAcceptThirdPartyCookies(popup, false)
            } else {
                WebViewCompat.getProfile(popup).cookieManager.setAcceptThirdPartyCookies(popup, false)
            }
        }
        val session = PendingPopup(popup)
        ownerPopups += session
        popup.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                if (view !== popup || session.closed || request == null || !request.isForMainFrame) return false
                val target = request.url.toString()
                if (target == ABOUT_BLANK) return false
                routePopupNavigation(session, ownerPopups, target, onTarget)
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (view !== popup || session.closed || url == null) return
                if (url == ABOUT_BLANK || url.startsWith("about:")) return
                view.stopLoading()
                routePopupNavigation(session, ownerPopups, url, onTarget)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (view !== popup || request?.isForMainFrame != true) return
                if (request.url.toString() != ABOUT_BLANK) {
                    destroyPopup(session, ownerPopups)
                }
            }

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                handler?.cancel()
                if (view === popup) destroyPopup(session, ownerPopups)
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                if (view === popup) destroyPopup(session, ownerPopups)
                return true
            }
        }
        popup.webChromeClient = object : WebChromeClient() {
            override fun onCloseWindow(window: WebView?) {
                if (window === popup) destroyPopup(session, ownerPopups)
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.deny()
            }
        }
        popup.setDownloadListener { _, _, _, _, _ ->
            showNotice(R.string.notice_page_guard)
        }
        val timeout = Runnable { destroyPopup(session, ownerPopups) }
        session.timeoutRunnable = timeout
        mainHandler.postDelayed(timeout, POPUP_TIMEOUT_MS)
        return PopupHandle(popup, session)
    }

    private fun routePopupNavigation(
        session: PendingPopup,
        ownerPopups: MutableList<PendingPopup>,
        target: String,
        onTarget: (PendingPopup, String) -> Unit,
    ) {
        if (session.closed || session.routing) return
        session.routing = true
        session.webView.stopLoading()
        mainHandler.post {
            if (session.closed) return@post
            destroyPopup(session, ownerPopups)
            if (!activityDestroyed) {
                onTarget(session, target)
            }
        }
    }

    private fun destroyPopup(session: PendingPopup, ownerPopups: MutableList<PendingPopup>) {
        if (session.closed) return
        session.closed = true
        session.timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        ownerPopups.remove(session)
        runCatching {
            session.webView.stopLoading()
            session.webView.destroy()
        }
    }

    private fun destroyPopups(popups: MutableList<PendingPopup>) {
        popups.toList().forEach { destroyPopup(it, popups) }
    }

    private fun handleMainPopupTarget(url: String) {
        when (val decision = sitePolicy.routeFromMain(url)) {
            MainNavigationDecision.Allow -> {
                showMain()
                loadMainUrl(url)
            }
            is MainNavigationDecision.OpenExternal -> openExternalTab(decision.url)
            MainNavigationDecision.Block -> showNotice(blockedNoticeFor(url))
        }
    }

    private fun handleExternalPopupTarget(tab: ExternalTab, url: String) {
        if (tab.closed) return
        when (sitePolicy.routeFromExternal(url)) {
            ExternalNavigationDecision.Allow -> {
                tab.errorTitle = null
                tab.errorDetail = null
                tab.failedUrl = null
                tab.webView.loadUrl(url)
            }
            ExternalNavigationDecision.Block -> showNotice(
                if (sitePolicy.isMainOrigin(url)) {
                    R.string.notice_external_main_blocked
                } else {
                    R.string.notice_https_only
                },
            )
        }
    }

    private fun showMain() {
        if (fatalView != null) return
        val previousTab = activeExternalTab()
        val hadExternal = activeExternalTabId != null
        if (previousTab != null && lifecycleResumed) {
            previousTab.webView.onPause()
        }
        activeExternalTabId = null
        externalBar.visibility = View.GONE
        externalTabs.forEach { tab ->
            if (!tab.closed) tab.webView.visibility = View.GONE
        }
        if (::mainWebView.isInitialized) {
            mainWebView.visibility = View.VISIBLE
            if (lifecycleResumed && hadExternal) {
                mainWebView.onResume()
            }
        }
        renderForeground()
    }

    private fun showExternalTab(tab: ExternalTab) {
        if (tab.closed || fatalView != null) return
        val previousTab = activeExternalTab()
        if (previousTab !== tab) {
            if (activeExternalTabId == null && lifecycleResumed && ::mainWebView.isInitialized) {
                mainWebView.onPause()
            } else if (previousTab != null && lifecycleResumed) {
                previousTab.webView.onPause()
            }
            activeExternalTabId = tab.id
            if (::mainWebView.isInitialized) {
                mainWebView.visibility = View.GONE
            }
            externalTabs.forEach { candidate ->
                candidate.webView.visibility = if (candidate.id == tab.id && !candidate.closed) {
                    View.VISIBLE
                } else {
                    View.GONE
                }
            }
            externalBar.visibility = View.VISIBLE
            if (lifecycleResumed) {
                tab.webView.onResume()
            }
        }
        renderForeground()
    }

    private fun closeExternalTab(tab: ExternalTab) {
        if (tab.closed) return
        val wasActive = activeExternalTabId == tab.id
        tab.closed = true
        destroyPopups(tab.popups)
        tab.popups.clear()
        externalTabs.remove(tab)
        removeAndDestroyWebView(tab.webView)
        deleteProfileBestEffort(tab.profileName, allowRetry = true)
        if (wasActive) {
            showMain()
            if (drawerOpen) closeDrawer(immediate = true)
        } else if (drawerOpen) {
            rebuildDrawerRows()
        }
    }

    private fun refreshExternalTab(tab: ExternalTab) {
        if (tab.closed) return
        if (tab.errorTitle != null) {
            retryExternalTab(tab)
            return
        }
        if (tab.webView.url.isNullOrBlank()) {
            tab.webView.loadUrl(tab.initialUrl)
        } else {
            tab.webView.reload()
        }
    }

    private fun retryCurrentPage() {
        val tab = activeExternalTab()
        if (tab != null) {
            retryExternalTab(tab)
            return
        }
        val target = mainFailedUrl?.takeIf { sitePolicy.isMainOrigin(it) }
            ?: currentMainUrl.takeIf { sitePolicy.isMainOrigin(it) }
            ?: sitePolicy.siteHomeUrl
        mainFailedUrl = null
        mainErrorTitle = null
        mainErrorDetail = null
        mainLoading = true
        renderForeground()
        loadMainUrl(target)
    }

    private fun refreshMainPage() {
        if (fatalView != null) return
        val target = currentMainUrl.takeIf { sitePolicy.isMainOrigin(it) } ?: sitePolicy.siteHomeUrl
        if (drawerOpen) closeDrawer(immediate = true)
        showMain()
        loadMainUrl(target)
    }

    private fun retryExternalTab(tab: ExternalTab) {
        if (tab.closed) return
        val target = tab.failedUrl?.takeIf { sitePolicy.isAllowedExternalUrl(it) }
            ?: tab.currentUrl.takeIf { sitePolicy.isAllowedExternalUrl(it) }
            ?: tab.initialUrl
        tab.errorTitle = null
        tab.errorDetail = null
        tab.failedUrl = null
        tab.loading = true
        tab.progress = 0
        notifyExternalTabChanged(tab)
        tab.webView.loadUrl(target)
    }

    private fun loadMainUrl(url: String) {
        if (!sitePolicy.isMainOrigin(url) || !::mainWebView.isInitialized) return
        currentMainUrl = url
        mainLoaded = false
        mainFailedUrl = null
        mainErrorTitle = null
        mainErrorDetail = null
        mainLoading = true
        renderForeground()
        mainWebView.stopLoading()
        mainWebView.loadUrl(url, MAIN_REVALIDATE_HEADERS)
    }

    private fun renderForeground() {
        if (fatalView != null) return
        val activeTab = activeExternalTab()
        if (activeTab == null) {
            if (externalBar.visibility != View.GONE) {
                externalBar.visibility = View.GONE
            }
            if (::mainWebView.isInitialized) {
                mainWebView.visibility = View.VISIBLE
            }
            externalTabs.forEach { tab ->
                if (!tab.closed) tab.webView.visibility = View.GONE
            }
        } else {
            externalBar.visibility = View.VISIBLE
            if (::mainWebView.isInitialized) {
                mainWebView.visibility = View.GONE
            }
            externalTabs.forEach { tab ->
                tab.webView.visibility = if (tab.id == activeTab.id && !tab.closed) {
                    View.VISIBLE
                } else {
                    View.GONE
                }
            }
            updateExternalBar(activeTab)
        }
        renderContentOverlays()
        updateMainProgressVisibility()
        updateDrawerRows()
    }

    private fun renderContentOverlays() {
        val activeTab = activeExternalTab()
        if (activeTab == null) {
            externalLoadingOverlay.visibility = View.GONE
            val hasError = mainErrorTitle != null
            mainLoadingOverlay.visibility = if (!hasError && !mainLoaded) View.VISIBLE else View.GONE
            errorOverlay.visibility = if (hasError) View.VISIBLE else View.GONE
            if (hasError) {
                errorTitle.text = mainErrorTitle
                errorDetail.text = mainErrorDetail.orEmpty()
                errorHomeButton.visibility = View.GONE
            }
        } else {
            mainLoadingOverlay.visibility = View.GONE
            val hasError = activeTab.errorTitle != null
            errorOverlay.visibility = if (hasError) View.VISIBLE else View.GONE
            if (hasError) {
                errorTitle.text = activeTab.errorTitle
                errorDetail.text = activeTab.errorDetail.orEmpty()
                errorHomeButton.visibility = View.VISIBLE
            }
            externalLoadingOverlay.visibility = if (!hasError && activeTab.loading && !activeTab.hasLoadedOnce) {
                View.VISIBLE
            } else {
                View.GONE
            }
            externalLoadingLabel.text = getString(
                R.string.external_loading_host,
                sitePolicy.displayHostFor(activeTab.currentUrl, activeTab.initialHost),
            )
        }
    }

    private fun updateMainProgressVisibility() {
        if (!::mainWebView.isInitialized) return
        val visible = activeExternalTabId == null && mainLoading && mainLoaded
        mainProgress.visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun updateExternalBar(tab: ExternalTab) {
        externalTitle.text = tab.title.ifBlank { getString(R.string.tab_external_fallback) }
        externalDomain.text = sitePolicy.displayHostFor(tab.currentUrl, tab.initialHost)
        updateExternalBarProgress(tab)
    }

    private fun updateExternalBarProgress(tab: ExternalTab) {
        if (tab.id != activeExternalTabId || tab.closed) return
        if (tab.loading) {
            externalProgress.visibility = View.VISIBLE
            externalProgress.progress = tab.progress.coerceIn(0, 100)
        } else {
            externalProgress.visibility = View.GONE
        }
    }

    private fun notifyExternalTabChanged(tab: ExternalTab) {
        if (tab.closed) return
        if (tab.id == activeExternalTabId) {
            updateExternalBar(tab)
            renderContentOverlays()
        }
        updateDrawerRows()
    }

    private fun activeExternalTab(): ExternalTab? {
        val id = activeExternalTabId ?: return null
        return externalTabs.firstOrNull { it.id == id && !it.closed }
    }

    private fun handleExternalRendererGone(tab: ExternalTab) {
        if (tab.closed || activityDestroyed) return
        closeExternalTab(tab)
        showNotice(R.string.notice_renderer_restarted)
    }

    private fun recoverMainAfterRendererGone() {
        if (activityDestroyed) return
        val target = currentMainUrl.takeIf { sitePolicy.isMainOrigin(it) } ?: sitePolicy.siteHomeUrl
        destroyPopups(mainPopups)
        mainPopups.clear()
        if (::mainWebView.isInitialized) {
            removeAndDestroyWebView(mainWebView)
        }
        mainLoaded = false
        mainLoading = true
        mainFailedUrl = null
        mainErrorTitle = null
        mainErrorDetail = null
        val newWebView = createMainWebView()
        if (newWebView == null) {
            showFatalError(getString(R.string.fatal_webview))
            return
        }
        mainWebView = newWebView
        showMain()
        loadMainUrl(target)
        showNotice(R.string.notice_renderer_restarted)
    }

    private fun openDrawer() {
        if (drawerOpen || fatalView != null) return
        drawerOpen = true
        backController.reset()
        updateDrawerWidth()
        rebuildDrawerRows()
        drawerLayer.visibility = View.VISIBLE
        browserPane.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        drawerPanel.animate().cancel()
        drawerScrim.animate().cancel()
        val hiddenWidth = drawerPanel.layoutParams.width.coerceAtLeast(0)
        drawerPanel.translationX = -hiddenWidth.toFloat()
        drawerScrim.alpha = 0f
        drawerPanel.animate()
            .translationX(0f)
            .setDuration(DRAWER_ANIMATION_MS)
            .setInterpolator(DecelerateInterpolator())
            .start()
        drawerScrim.animate()
            .alpha(1f)
            .setDuration(DRAWER_ANIMATION_MS)
            .start()
        drawerHandle.contentDescription = getString(R.string.drawer_close)
        drawerLayer.announceForAccessibility(getString(R.string.drawer_title))
    }

    private fun closeDrawer(immediate: Boolean = false) {
        if (!drawerOpen) return
        drawerOpen = false
        drawerPanel.animate().cancel()
        drawerScrim.animate().cancel()
        browserPane.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        drawerHandle.contentDescription = getString(R.string.drawer_open)
        if (immediate) {
            drawerPanel.translationX = -drawerPanel.layoutParams.width.coerceAtLeast(0).toFloat()
            drawerScrim.alpha = 1f
            drawerLayer.visibility = View.GONE
        } else {
            val hiddenWidth = if (drawerPanel.width > 0) drawerPanel.width else drawerPanel.layoutParams.width
            drawerPanel.animate()
                .translationX(-hiddenWidth.coerceAtLeast(0).toFloat())
                .setDuration(DRAWER_ANIMATION_MS)
                .setInterpolator(AccelerateInterpolator())
                .withEndAction {
                    if (!drawerOpen) drawerLayer.visibility = View.GONE
                }
                .start()
            drawerScrim.animate()
                .alpha(0f)
                .setDuration(DRAWER_ANIMATION_MS)
                .start()
        }
    }

    private fun updateDrawerWidth() {
        val availableWidth = if (root.width > 0) {
            root.width - root.paddingLeft - root.paddingRight
        } else {
            resources.displayMetrics.widthPixels
        }
        if (availableWidth <= 0) return
        val desired = resources.getDimensionPixelSize(R.dimen.drawer_width)
        val width = desired.coerceAtMost((availableWidth * 0.88f).toInt().coerceAtLeast(1))
        val params = drawerPanel.layoutParams
        if (params.width != width) {
            params.width = width
            drawerPanel.layoutParams = params
        }
    }

    private fun rebuildDrawerRows() {
        tabList.removeAllViews()
        drawerRowViews.clear()
        tabList.addView(inflateDrawerRow(null).root)
        externalTabs.forEach { tab ->
            if (!tab.closed) tabList.addView(inflateDrawerRow(tab).root)
        }
        updateDrawerRows()
    }

    private fun inflateDrawerRow(tab: ExternalTab?): DrawerRowViews {
        val row = layoutInflater.inflate(R.layout.item_drawer_tab, tabList, false)
        val views = DrawerRowViews(
            root = row,
            marker = row.findViewById(R.id.tabActiveMarker),
            title = row.findViewById(R.id.tabTitle),
            subtitle = row.findViewById(R.id.tabSubtitle),
            loading = row.findViewById(R.id.tabLoading),
            close = row.findViewById(R.id.tabClose),
        )
        val key = tab?.id ?: MAIN_TAB_KEY
        drawerRowViews[key] = views
        if (tab == null) {
            views.close.visibility = View.GONE
            row.setOnClickListener {
                showMain()
                closeDrawer(immediate = true)
            }
        } else {
            views.close.visibility = View.VISIBLE
            row.setOnClickListener {
                if (!tab.closed) {
                    showExternalTab(tab)
                    closeDrawer(immediate = true)
                }
            }
            views.close.setOnClickListener {
                if (!tab.closed) {
                    closeExternalTab(tab)
                }
            }
        }
        return views
    }

    private fun updateDrawerRows() {
        if (!drawerOpen || !::sitePolicy.isInitialized) return
        val activeId = activeExternalTabId
        for ((key, row) in drawerRowViews) {
            val tab = if (key == MAIN_TAB_KEY) {
                null
            } else {
                externalTabs.firstOrNull { it.id == key && !it.closed } ?: continue
            }
            val isCurrent = (tab == null && activeId == null) || (tab != null && tab.id == activeId)
            val title = if (tab == null) {
                getString(R.string.tab_main_title)
            } else {
                tab.title.ifBlank { getString(R.string.tab_external_fallback) }
            }
            val host = if (tab == null) {
                sitePolicy.displayHost
            } else {
                sitePolicy.displayHostFor(tab.currentUrl, tab.initialHost)
            }
            val status = when {
                tab == null -> getString(R.string.tab_main_status)
                tab.errorTitle != null -> getString(R.string.tab_status_error)
                tab.loading -> getString(R.string.tab_status_loading)
                else -> getString(R.string.tab_status_opened)
            }
            val subtitle = if (isCurrent) {
                getString(
                    R.string.tab_state_current_format,
                    host,
                    status,
                    getString(R.string.tab_status_current),
                )
            } else {
                getString(R.string.tab_state_format, host, status)
            }
            row.title.text = title
            row.subtitle.text = subtitle
            row.marker.visibility = if (isCurrent) View.VISIBLE else View.INVISIBLE
            row.loading.visibility = if (tab != null && tab.loading && tab.errorTitle == null) {
                View.VISIBLE
            } else {
                View.GONE
            }
            row.root.isSelected = isCurrent
            row.root.contentDescription = "$title，$subtitle"
            row.root.setBackgroundResource(
                if (isCurrent) R.drawable.bg_tab_row_current else R.drawable.bg_tab_row_ripple,
            )
            if (tab != null) {
                row.close.contentDescription = getString(R.string.drawer_close_named, title)
            }
        }
    }

    private fun cleanupStaleProfiles() {
        if (!multiProfileSupported) return
        runCatching {
            val store = ProfileStore.getInstance()
            store.allProfileNames
                .filter { it.startsWith(PROFILE_PREFIX) }
                .forEach { name -> runCatching { store.deleteProfile(name) } }
        }
    }

    private fun deleteProfileBestEffort(profileName: String, allowRetry: Boolean) {
        if (!multiProfileSupported) return
        try {
            ProfileStore.getInstance().deleteProfile(profileName)
        } catch (_: IllegalStateException) {
            if (allowRetry) {
                mainHandler.postDelayed({
                    runCatching { ProfileStore.getInstance().deleteProfile(profileName) }
                }, PROFILE_DELETE_RETRY_MS)
            }
        } catch (_: Exception) {
        }
    }

    private fun removeAndDestroyWebView(webView: WebView) {
        runCatching {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.destroy()
        }
    }

    private fun handleShowFileChooser(
        filePathCallback: ValueCallback<Array<Uri>>?,
        params: WebChromeClient.FileChooserParams?,
    ): Boolean {
        if (filePathCallback == null || params == null) {
            filePathCallback?.onReceiveValue(null)
            return false
        }
        return fileChooser.open(filePathCallback, params) {
            showNotice(R.string.notice_file_picker_unavailable)
        }
    }

    private fun handleDownload(
        sourceWebView: WebView,
        rawUrl: String?,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
    ) {
        if (activityDestroyed) return
        val url = rawUrl?.takeIf { it.isNotBlank() } ?: return
        val fromMain = sourceWebView === mainWebView
        val tab = if (fromMain) null else externalTabs.firstOrNull { it.webView === sourceWebView && !it.closed }
        if (fromMain && activeExternalTabId != null || !fromMain && (tab == null || tab.id != activeExternalTabId)) {
            return
        }
        if (!sitePolicy.isDownloadAllowed(url, fromMainWebView = fromMain)) {
            val scheme = runCatching { URI(url).scheme?.lowercase() }.getOrNull()
            showNotice(
                if (scheme != "https") {
                    R.string.notice_download_https_only
                } else {
                    R.string.notice_download_owner_mismatch
                },
            )
            return
        }
        if (siteDownloadInFlight) {
            showNotice(R.string.notice_download_busy)
            return
        }
        val rawName = DownloadPolicy.parseContentDispositionFileName(contentDisposition)
            ?: runCatching { URLUtil.guessFileName(url, null, mimeType) }.getOrNull()
        if (rawName.isNullOrBlank()) {
            showNotice(R.string.notice_download_empty_name)
        }
        val fallbackName = if (mimeType == APK_MIME_TYPE) "download.apk" else "download.bin"
        val fileName = DownloadPolicy.sanitizeFileName(rawName, fallbackName)
        val cookieManager = if (fromMain) {
            CookieManager.getInstance()
        } else {
            tab!!.cookieManager
        }
        siteDownloadInFlight = true
        showNotice(getString(R.string.notice_download_started, fileName))
        val downloader = SiteFileDownloader(contentResolver, sitePolicy)
        siteDownloadExecutor.execute {
            val saved = runCatching {
                downloader.download(url, fileName, mimeType, userAgent, cookieManager::getCookie)
            }.getOrDefault(false)
            runOnMain {
                siteDownloadInFlight = false
                val message = if (saved) R.string.notice_download_finished else R.string.notice_download_failed
                showNotice(getString(message, fileName))
            }
        }
    }

    private fun checkForUpdates(manual: Boolean) {
        if (activityDestroyed) return
        if (downloadInFlight) {
            if (manual) showNotice(R.string.update_in_progress)
            return
        }
        if (updateCheckInFlight) {
            if (manual) showNotice(R.string.update_checking)
            return
        }
        updateCheckInFlight = true
        updateCheckButtonState()
        val generation = ++updateCheckGeneration
        updateExecutor.execute {
            val result = updateClient.check()
            runOnMain {
                if (generation != updateCheckGeneration) return@runOnMain
                updateCheckInFlight = false
                updateCheckButtonState()
                if (activityDestroyed) return@runOnMain
                when (result) {
                    UpdateCheckResult.NoRelease -> if (manual) showNotice(R.string.update_latest)
                    UpdateCheckResult.Failed -> if (manual) {
                        showInfoDialog(
                            getString(R.string.check_update),
                            getString(R.string.update_check_failed),
                        )
                    }
                    is UpdateCheckResult.Available -> handleUpdateDownload(result.download, manual)
                }
            }
        }
    }

    private fun handleUpdateDownload(download: UpdateDownload, manual: Boolean) {
        if (!lifecycleResumed) {
            deferredDownload = download
            return
        }
        val manifest = download.manifest
        when (val decision = UpdateRules.evaluate(BuildConfig.VERSION_CODE, manifest)) {
            UpdateDecision.UpToDate -> {
                knownRequiredDownload = null
                if (manual) showNotice(R.string.update_latest)
            }
            is UpdateDecision.Available -> {
                if (decision.required) {
                    knownRequiredDownload = download
                    showUpdateDialog(download, required = true)
                } else {
                    knownRequiredDownload = null
                    val skipped = getSharedPreferences(PREFS_UPDATE, MODE_PRIVATE)
                        .getInt(KEY_SKIPPED_VERSION, 0)
                    if (manual || UpdateRules.shouldNotifyAuto(manifest, skipped)) {
                        showUpdateDialog(download, required = false)
                    }
                }
            }
        }
    }

    private fun showUpdateDialog(download: UpdateDownload, required: Boolean) {
        if (activityDestroyed) return
        dismissInfoDialog()
        dismissUpdateDialog()
        val manifest = download.manifest
        val notes = manifest.notes.trim().ifEmpty { getString(R.string.update_notes_fallback) }
        val body = getString(
            if (required) R.string.update_required_body else R.string.update_dialog_body,
            manifest.versionName,
            download.provider.displayName,
            notes,
        )
        val builder = newDialogBuilder()
            .setTitle(if (required) R.string.update_required_title else R.string.update_title)
            .setMessage(body)
            .setPositiveButton(R.string.update_action) { _, _ ->
                startUpdateDownload(download, required)
            }
        if (required) {
            builder.setNegativeButton(R.string.exit_app) { _, _ -> exitApp() }
            builder.setCancelable(false)
        } else {
            builder.setNegativeButton(R.string.later) { _, _ ->
                saveSkippedVersion(manifest.versionCode)
            }
            builder.setOnCancelListener {
                saveSkippedVersion(manifest.versionCode)
            }
        }
        val dialog = builder.create()
        dialog.setOnDismissListener {
            if (updateDialog === dialog) updateDialog = null
        }
        updateDialog = dialog
        dialog.show()
    }

    private fun startUpdateDownload(download: UpdateDownload, required: Boolean) {
        if (activityDestroyed) return
        if (downloadInFlight) {
            showNotice(R.string.update_in_progress)
            return
        }
        dismissUpdateDialog()
        val session = DownloadSession(download, required)
        val preparer = UpdatePackagePreparer(applicationContext, appUserAgent())
        session.preparer = preparer
        activeDownloadSession = session
        downloadInFlight = true
        updateCheckButtonState()
        val dialog = createProgressDialog(session)
        session.dialog = dialog
        updateExecutor.execute {
            val result = preparer.prepare(
                download = download,
                onProgress = { downloaded, total ->
                    runOnMain {
                        if (session === activeDownloadSession) {
                            updateDownloadProgress(session, downloaded, total)
                        }
                    }
                },
                isCancelled = { session.cancelled.get() },
            )
            runOnMain {
                if (session !== activeDownloadSession) return@runOnMain
                downloadInFlight = false
                activeDownloadSession = null
                session.dialog?.dismiss()
                updateCheckButtonState()
                if (activityDestroyed) return@runOnMain
                when (result) {
                    is PrepareResult.Ready -> handleVerifiedUpdate(result.file, download, required)
                    PrepareResult.Cancelled -> if (session.userCancelled) {
                        showUpdateDialog(download, required = required)
                    }
                    is PrepareResult.Failed -> showUpdateFailureDialog(download, required, result.error)
                }
            }
        }
    }

    private fun createProgressDialog(session: DownloadSession): AlertDialog {
        val content = layoutInflater.inflate(R.layout.dialog_update_progress, null)
        val title = content.findViewById<TextView>(R.id.updateProgressTitle)
        val bar = content.findViewById<ProgressBar>(R.id.updateProgressBar)
        val detail = content.findViewById<TextView>(R.id.updateProgressDetail)
        session.progressTitle = title
        session.progressBar = bar
        session.progressDetail = detail
        bar.progress = 0
        detail.text = getString(
            R.string.update_progress_detail,
            0,
            Formatter.formatShortFileSize(this, 0),
            Formatter.formatShortFileSize(this, session.download.manifest.sizeBytes),
        )
        val dialog = newDialogBuilder()
            .setView(content)
            .setNegativeButton(R.string.cancel) { _, _ -> cancelDownload(session) }
            .setCancelable(false)
            .create()
        dialog.setOnDismissListener {
            if (session.dialog === dialog) session.dialog = null
        }
        dialog.show()
        return dialog
    }

    private fun updateDownloadProgress(session: DownloadSession, downloaded: Long, total: Long) {
        val bar = session.progressBar ?: return
        val detail = session.progressDetail ?: return
        val title = session.progressTitle
        val percent = if (total > 0L) {
            ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
        } else {
            0
        }
        if (total > 0L && downloaded >= total) {
            title?.setText(R.string.update_verifying_title)
            bar.isIndeterminate = true
            detail.text = getString(R.string.update_verifying_title)
        } else {
            bar.isIndeterminate = false
            bar.progress = percent
            detail.text = getString(
                R.string.update_progress_detail,
                percent,
                Formatter.formatShortFileSize(this, downloaded),
                Formatter.formatShortFileSize(this, total),
            )
        }
    }

    private fun cancelDownload(session: DownloadSession) {
        if (session.cancelled.compareAndSet(false, true)) {
            session.userCancelled = true
            session.preparer?.cancelActive()
            session.dialog?.dismiss()
        }
    }

    private fun showUpdateFailureDialog(
        download: UpdateDownload,
        required: Boolean,
        error: UpdateError,
    ) {
        if (activityDestroyed) return
        dismissInfoDialog()
        dismissUpdateDialog()
        val builder = newDialogBuilder()
            .setTitle(R.string.update_failed_title)
            .setMessage(getString(R.string.update_failed_message, updateErrorText(error)))
            .setPositiveButton(R.string.retry) { _, _ ->
                startUpdateDownload(download, required)
            }
        if (required) {
            builder.setNegativeButton(R.string.exit_app) { _, _ -> exitApp() }
            if (error == UpdateError.NETWORK) {
                builder.setNeutralButton(R.string.continue_to_main) { _, _ -> }
            }
            builder.setCancelable(false)
        } else {
            builder.setNegativeButton(R.string.later) { _, _ -> }
        }
        val dialog = builder.create()
        dialog.setOnDismissListener {
            if (updateDialog === dialog) updateDialog = null
        }
        updateDialog = dialog
        dialog.show()
    }

    private fun handleVerifiedUpdate(file: File, download: UpdateDownload, required: Boolean) {
        val pending = PendingInstall(file, download, required)
        if (canRequestPackageInstalls()) {
            launchSystemInstaller(pending)
        } else {
            launchUnknownSourcesSettings(pending)
        }
    }

    private fun canRequestPackageInstalls(): Boolean {
        return packageManager.canRequestPackageInstalls()
    }

    private fun launchUnknownSourcesSettings(pending: PendingInstall) {
        pendingInstall = pending
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:$packageName"),
        )
        try {
            unknownSourcesLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            showNotice(R.string.install_permission_failed)
            showInstallPermissionDialog(pending)
        } catch (_: Exception) {
            showNotice(R.string.install_permission_failed)
            showInstallPermissionDialog(pending)
        }
    }

    private fun showInstallPermissionDialog(pending: PendingInstall) {
        if (activityDestroyed) return
        dismissPermissionDialog()
        val builder = newDialogBuilder()
            .setTitle(R.string.update_install_permission_title)
            .setMessage(R.string.update_install_permission_message)
            .setPositiveButton(R.string.go_settings) { _, _ ->
                launchUnknownSourcesSettings(pending)
            }
        if (pending.required) {
            builder.setNegativeButton(R.string.exit_app) { _, _ ->
                pendingInstall = null
                exitApp()
            }
            builder.setCancelable(false)
        } else {
            builder.setNegativeButton(R.string.later) { _, _ ->
                pendingInstall = null
            }
            builder.setOnCancelListener { pendingInstall = null }
        }
        val dialog = builder.create()
        dialog.setOnDismissListener {
            if (permissionDialog === dialog) permissionDialog = null
        }
        permissionDialog = dialog
        dialog.show()
    }

    private fun launchSystemInstaller(pending: PendingInstall) {
        if (!canRequestPackageInstalls()) {
            launchUnknownSourcesSettings(pending)
            return
        }
        val updateDir = File(cacheDir, UPDATE_CACHE_DIR).canonicalFile
        val apkFile = runCatching { pending.file.canonicalFile }.getOrNull()
        val insideUpdateDir = apkFile != null &&
            apkFile.path.startsWith(updateDir.path + File.separator)
        if (apkFile == null || !insideUpdateDir || !apkFile.isFile) {
            pendingInstall = null
            showUpdateFailureDialog(pending.download, pending.required, UpdateError.APK_INVALID)
            return
        }
        val verificationError = ApkVerifier(applicationContext).verify(apkFile, pending.download.manifest)
        if (verificationError != null) {
            pendingInstall = null
            runCatching { apkFile.delete() }
            showUpdateFailureDialog(pending.download, pending.required, verificationError)
            return
        }
        val uri = try {
            FileProvider.getUriForFile(
                this,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                apkFile,
            )
        } catch (_: Exception) {
            pendingInstall = null
            showInfoDialog(
                getString(R.string.update_failed_title),
                getString(R.string.update_io_error),
            )
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        pendingInstall = null
        awaitingInstallerReturn = true
        try {
            startActivity(intent)
            showNotice(R.string.update_install_ready)
        } catch (_: ActivityNotFoundException) {
            awaitingInstallerReturn = false
            showInfoDialog(
                getString(R.string.update_failed_title),
                getString(R.string.installer_unavailable),
            )
        } catch (_: Exception) {
            awaitingInstallerReturn = false
            showInfoDialog(
                getString(R.string.update_failed_title),
                getString(R.string.installer_unavailable),
            )
        }
    }

    private fun showIsolationUnavailableDialog() {
        if (activityDestroyed || isolationDialog?.isShowing == true) return
        val dialog = newDialogBuilder()
            .setTitle(R.string.update_unavailable)
            .setMessage(R.string.update_unavailable_message)
            .setPositiveButton(R.string.update_webview) { _, _ -> openCurrentWebViewSettings() }
            .setNegativeButton(R.string.later, null)
            .create()
        dialog.setOnDismissListener {
            if (isolationDialog === dialog) isolationDialog = null
        }
        isolationDialog = dialog
        dialog.show()
    }

    private fun openCurrentWebViewSettings() {
        val packageName = runCatching { WebView.getCurrentWebViewPackage()?.packageName }.getOrNull()
        if (packageName.isNullOrBlank()) {
            showNotice(R.string.update_unavailable_message)
            return
        }
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName"),
        )
        runCatching { startActivity(intent) }.onFailure {
            showNotice(R.string.update_unavailable_message)
        }
    }

    private fun showInfoDialog(title: String, message: String) {
        if (activityDestroyed) return
        dismissInfoDialog()
        val dialog = newDialogBuilder()
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(R.string.got_it, null)
            .create()
        dialog.setOnDismissListener {
            if (infoDialog === dialog) infoDialog = null
        }
        infoDialog = dialog
        dialog.show()
    }

    private fun newDialogBuilder(): AlertDialog.Builder {
        return AlertDialog.Builder(this, R.style.Theme_Hundun_Dialog)
    }

    private fun dismissUpdateDialog() {
        updateDialog?.dismiss()
        updateDialog = null
    }

    private fun dismissInfoDialog() {
        infoDialog?.dismiss()
        infoDialog = null
    }

    private fun dismissPermissionDialog() {
        permissionDialog?.dismiss()
        permissionDialog = null
    }

    private fun dismissAllDialogs() {
        dismissUpdateDialog()
        dismissInfoDialog()
        dismissPermissionDialog()
        isolationDialog?.dismiss()
        isolationDialog = null
        activeDownloadSession?.dialog?.dismiss()
    }

    private fun updateCheckButtonState() {
        val busy = updateCheckInFlight || downloadInFlight
        checkUpdateButton.isEnabled = !busy
        checkUpdateButton.alpha = if (busy) 0.55f else 1f
        checkUpdateButton.text = when {
            downloadInFlight -> getString(R.string.updating_app)
            updateCheckInFlight -> getString(R.string.checking_update)
            else -> getString(R.string.check_update)
        }
    }

    private fun saveSkippedVersion(versionCode: Int) {
        getSharedPreferences(PREFS_UPDATE, MODE_PRIVATE)
            .edit()
            .putInt(KEY_SKIPPED_VERSION, versionCode)
            .apply()
    }

    private fun updateErrorText(error: UpdateError): String {
        return getString(
            when (error) {
                UpdateError.STORAGE_LOW -> R.string.update_storage_low
                UpdateError.NETWORK -> R.string.update_network_error
                UpdateError.SIZE_MISMATCH -> R.string.update_size_error
                UpdateError.HASH_MISMATCH -> R.string.update_hash_error
                UpdateError.APK_INVALID -> R.string.update_apk_invalid
                UpdateError.PACKAGE_MISMATCH -> R.string.update_package_error
                UpdateError.SIGNATURE_MISMATCH -> R.string.update_signature_error
                UpdateError.IO -> R.string.update_io_error
            },
        )
    }

    private fun loadErrorDetail(errorCode: Int): String {
        return getString(
            when (errorCode) {
                WebViewClient.ERROR_HOST_LOOKUP -> R.string.load_error_host
                WebViewClient.ERROR_CONNECT -> R.string.load_error_connect
                WebViewClient.ERROR_TIMEOUT -> R.string.load_error_timeout
                WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> R.string.load_error_ssl
                else -> R.string.load_error_generic
            },
        )
    }

    private fun blockedNoticeFor(rawUrl: String): Int {
        val scheme = runCatching { URI(rawUrl).scheme?.lowercase() }.getOrNull()
        return if (scheme == null || scheme == "http" && !BuildConfig.DEBUG) {
            R.string.notice_https_only
        } else if (scheme != "https") {
            R.string.notice_https_only
        } else {
            R.string.notice_page_guard
        }
    }

    private fun resumeActiveWebView() {
        val tab = activeExternalTab()
        if (tab != null) {
            tab.webView.onResume()
        } else if (::mainWebView.isInitialized) {
            mainWebView.onResume()
        }
    }

    private fun showFatalError(message: String) {
        if (fatalView != null) return
        dismissAllDialogs()
        browserPane.visibility = View.GONE
        drawerLayer.visibility = View.GONE
        drawerHandle.visibility = View.GONE
        val view = layoutInflater.inflate(R.layout.view_fatal, root, false)
        view.findViewById<TextView>(R.id.fatalMessage).text = message
        view.findViewById<Button>(R.id.fatalRetryButton).setOnClickListener { recreate() }
        view.findViewById<Button>(R.id.fatalExitButton).setOnClickListener { finishAndRemoveTask() }
        root.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        fatalView = view
    }

    private fun exitApp() {
        finishAndRemoveTask()
    }

    private fun showNotice(@StringRes textRes: Int) {
        if (activityDestroyed) return
        showNotice(getString(textRes))
    }

    private fun showNotice(text: String) {
        if (activityDestroyed) return
        Toast.makeText(applicationContext, text, Toast.LENGTH_SHORT).show()
    }

    private fun appUserAgent(): String {
        return "HundunServerAndroid/${BuildConfig.VERSION_NAME} (Android ${Build.VERSION.RELEASE}; SDK ${Build.VERSION.SDK_INT})"
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (!activityDestroyed) block()
        } else {
            mainHandler.post {
                if (!activityDestroyed) block()
            }
        }
    }

    private fun restoreState(state: Bundle?) {
        if (state == null) return
        awaitingInstallerReturn = state.getBoolean(KEY_AWAITING_INSTALLER, false)
        knownRequiredDownload = restoreDownload(state, KEY_REQUIRED_PREFIX)
        val apkPath = state.getString(KEY_PENDING_APK)
        val download = restoreDownload(state, KEY_PENDING_PREFIX)
        if (apkPath != null && download != null) {
            val file = File(apkPath)
            if (file.isFile) {
                pendingInstall = PendingInstall(
                    file = file,
                    download = download,
                    required = state.getBoolean(KEY_PENDING_REQUIRED, false),
                )
            }
        }
    }

    private fun saveDownload(outState: Bundle, prefix: String, download: UpdateDownload) {
        saveManifest(outState, prefix, download.manifest)
        outState.putString(prefix + "provider", download.provider.name)
        outState.putString(prefix + "apkUrl", download.apkUrl)
    }

    private fun restoreDownload(state: Bundle, prefix: String): UpdateDownload? {
        val manifest = restoreManifest(state, prefix) ?: return null
        val provider = state.getString(prefix + "provider")
            ?.let { name -> UpdateProvider.entries.firstOrNull { it.name == name } }
            ?: return null
        val apkUrl = state.getString(prefix + "apkUrl") ?: return null
        if (!UpdateDownloadPolicy.isAllowedUrl(provider, apkUrl)) return null
        return UpdateDownload(provider = provider, manifest = manifest, apkUrl = apkUrl)
    }

    private fun saveManifest(outState: Bundle, prefix: String, manifest: UpdateManifest) {
        outState.putInt(prefix + "versionCode", manifest.versionCode)
        outState.putString(prefix + "versionName", manifest.versionName)
        outState.putInt(prefix + "minSupported", manifest.minSupportedVersionCode)
        outState.putString(prefix + "sha256", manifest.sha256)
        outState.putLong(prefix + "sizeBytes", manifest.sizeBytes)
        outState.putString(prefix + "apkAsset", manifest.apkAsset)
        outState.putString(prefix + "notes", manifest.notes)
    }

    private fun restoreManifest(state: Bundle, prefix: String): UpdateManifest? {
        if (!state.containsKey(prefix + "versionCode")) return null
        return UpdateRules.validate(
            versionCode = state.getInt(prefix + "versionCode"),
            versionName = state.getString(prefix + "versionName") ?: return null,
            minSupportedVersionCode = state.getInt(prefix + "minSupported"),
            sha256 = state.getString(prefix + "sha256") ?: return null,
            sizeBytes = state.getLong(prefix + "sizeBytes"),
            apkAsset = state.getString(prefix + "apkAsset") ?: return null,
            notes = state.getString(prefix + "notes") ?: return null,
        )
    }

    private data class PendingInstall(
        val file: File,
        val download: UpdateDownload,
        val required: Boolean,
    )

    private class DownloadSession(
        val download: UpdateDownload,
        val required: Boolean,
    ) {
        val cancelled = AtomicBoolean(false)
        var userCancelled = false
        var preparer: UpdatePackagePreparer? = null
        var dialog: AlertDialog? = null
        var progressTitle: TextView? = null
        var progressBar: ProgressBar? = null
        var progressDetail: TextView? = null
    }

    private class ExternalTab(
        val id: Long,
        val profileName: String,
        val webView: WebView,
        val cookieManager: CookieManager,
        val initialUrl: String,
        val initialHost: String,
    ) {
        var title: String = ""
        var currentUrl: String = initialUrl
        var loading: Boolean = true
        var hasLoadedOnce: Boolean = false
        var progress: Int = 0
        var errorTitle: String? = null
        var errorDetail: String? = null
        var failedUrl: String? = null
        var closed: Boolean = false
        val popups = mutableListOf<PendingPopup>()
    }

    private class PendingPopup(
        val webView: WebView,
    ) {
        var closed: Boolean = false
        var routing: Boolean = false
        var timeoutRunnable: Runnable? = null
    }

    private data class PopupHandle(
        val webView: WebView,
        val session: PendingPopup,
    )

    private data class DrawerRowViews(
        val root: View,
        val marker: View,
        val title: TextView,
        val subtitle: TextView,
        val loading: ProgressBar,
        val close: ImageButton,
    )

    companion object {
        private const val ABOUT_BLANK = "about:blank"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private val MAIN_REVALIDATE_HEADERS = mapOf(
            "Cache-Control" to "no-cache",
            "Pragma" to "no-cache",
        )
        private const val PROFILE_PREFIX = "hundun-ext-"
        private const val UPDATE_CACHE_DIR = "updates"
        private const val MAIN_TAB_KEY = 0L
        private const val DRAWER_ANIMATION_MS = 170L
        private const val DEFAULT_DRAWER_HANDLE_POSITION = 0.07f
        private const val POPUP_TIMEOUT_MS = 20_000L
        private const val PROFILE_DELETE_RETRY_MS = 300L
        private const val KEY_DRAWER_HANDLE_POSITION = "drawer_handle_position"
        private const val KEY_CONNECTION_ROUTE = "connection_route"
        private const val PREFS_UPDATE = "update_state"
        private const val KEY_SKIPPED_VERSION = "skipped_version_code"
        private const val KEY_AWAITING_INSTALLER = "awaiting_installer_return"
        private const val KEY_PENDING_APK = "pending_install_apk"
        private const val KEY_PENDING_REQUIRED = "pending_install_required"
        private const val KEY_PENDING_PREFIX = "pending_manifest_"
        private const val KEY_REQUIRED_PREFIX = "required_manifest_"
    }
}
