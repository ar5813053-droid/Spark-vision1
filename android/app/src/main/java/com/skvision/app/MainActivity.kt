package com.skvision.app

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import com.skvision.app.music.MusicLibrary
import com.skvision.app.music.MusicPlaybackService
import com.skvision.app.files.FileManagerBridge

import android.util.Base64

import com.skvision.app.ai.SparkAIManager

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.view.WindowManager
import android.os.Build
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Hosts the existing SK Vision web VR frontend and a separate Chromium WebView
 * used as the real browser engine (Google, YouTube, social sites).
 *
 * Architecture note: a pure HTML page cannot embed Android WebView inside a CSS3D
 * panel. This activity keeps the original Three.js experience in [vrWebView] and
 * presents the native browser as a controlled layer when JS calls SKVisionNative.
 */
class MainActivity : AppCompatActivity() {
    private var musicService: MusicPlaybackService? = null
    private var musicBound = false
    private val musicConn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val b = service as? MusicPlaybackService.LocalBinder
            musicService = b?.getService()
            musicBound = true
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            musicBound = false
            musicService = null
        }
    }


    private lateinit var vrWebView: WebView
    private lateinit var browserLayer: LinearLayout
    private lateinit var browserContainer: FrameLayout
    private lateinit var urlBar: EditText
    private lateinit var loadProgress: ProgressBar

    private val tabs = mutableListOf<WebView>()
    private var activeTab = -1
    private var pendingWebPermission: PermissionRequest? = null
    private var pendingGeoOrigin: String? = null
    private var pendingGeoCallback: GeolocationPermissions.Callback? = null

    /** Phase 4: live WebView frames into the VR floating panel */
    private var panelEngine: BrowserPanelEngine? = null
    /** Phase 12.4.7: up to 3 simultaneous live browser slots */
    private val panelEngines = linkedMapOf<String, BrowserPanelEngine>()
    private val lastFrameBySlot = linkedMapOf<String, String>()
    @Volatile private var activeBrowserSlot: String = "monC"
    private val LIVE_SLOTS = listOf("monC", "monL", "monR")
    private var sparkAI: SparkAIManager? = null
    @Volatile private var lastPanelFrameB64: String = ""


    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.any { it }
        pendingWebPermission?.let { req ->
            if (granted) req.grant(req.resources) else req.deny()
            pendingWebPermission = null
        }
        pendingGeoCallback?.let { cb ->
            cb.invoke(pendingGeoOrigin, granted, false)
            pendingGeoCallback = null
            pendingGeoOrigin = null
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        hideSystemUi()

        vrWebView = findViewById(R.id.vrWebView)
        browserLayer = findViewById(R.id.browserLayer)
        browserContainer = findViewById(R.id.browserContainer)
        urlBar = findViewById(R.id.urlBar)
        loadProgress = findViewById(R.id.loadProgress)

        setupVrWebView()
        setupChromeBar()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    browserLayer.visibility == View.VISIBLE -> {
                        val w = currentWebView()
                        if (w != null && w.canGoBack()) w.goBack()
                        else hideNativeBrowser()
                    }
                    vrWebView.canGoBack() -> vrWebView.goBack()
                    else -> finish()
                }
            }
        })
    }

    private fun hideSystemUi() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let {
            it.hide(WindowInsetsCompat.Type.systemBars())
            it.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupVrWebView() {
        CookieManager.getInstance().setAcceptCookie(true)
        val s = vrWebView.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.allowFileAccess = false
        s.allowContentAccess = true
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        s.cacheMode = WebSettings.LOAD_DEFAULT
        s.userAgentString = s.userAgentString // system Chromium UA
        vrWebView.setBackgroundColor(Color.BLACK)
        vrWebView.addJavascriptInterface(SKVisionBridge(this), "SKVisionNative")
        sparkAI = SparkAIManager(this, vrWebView)
        vrWebView.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest?) {
                // Camera/mic for the VR experience (MediaDevices)
                request ?: return
                runOnUiThread {
                    pendingWebPermission = request
                    requestAndroidPermissions(request.resources)
                }
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                pendingGeoOrigin = origin
                pendingGeoCallback = callback
                requestAndroidPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
            }
        }
        vrWebView.webViewClient = SecureWebViewClient({ _, _ -> }, { })
        // Bundled Phase-2/3 frontend
        vrWebView.loadUrl("file:///android_asset/www/index.html")
    }

    private fun setupChromeBar() {
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { browserBack() }
        findViewById<ImageButton>(R.id.btnFwd).setOnClickListener { browserForward() }
        findViewById<ImageButton>(R.id.btnReload).setOnClickListener { browserReload() }
        findViewById<ImageButton>(R.id.btnHome).setOnClickListener {
            browserNavigate("https://www.google.com/")
        }
        findViewById<ImageButton>(R.id.btnCloseBrowser).setOnClickListener { hideNativeBrowser() }
        findViewById<ImageButton>(R.id.btnChrome).setOnClickListener {
            openInChrome(currentBrowserUrl())
        }
        findViewById<ImageButton>(R.id.btnTabs).setOnClickListener { showTabPicker() }
        urlBar.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER)
            ) {
                browserNavigate(resolveInput(urlBar.text.toString()))
                true
            } else false
        }
    }

    /** Google-default search when the string is not a URL (mirrors web resolveNav). */
    private fun resolveInput(raw: String): String {
        val s = raw.trim()
        if (s.isEmpty()) return "https://www.google.com/"
        if (s.startsWith("http://", true) || s.startsWith("https://", true)) return s
        if (s.contains(' ')) {
            return "https://www.google.com/search?q=" + Uri.encode(s)
        }
        if (s.contains('.') && !s.contains(' ')) {
            return "https://$s"
        }
        return "https://www.google.com/search?q=" + Uri.encode(s)
    }

    fun showNativeBrowser(url: String) {
        if (tabs.isEmpty()) browserNewTab(url) else browserNavigate(url)
        browserLayer.visibility = View.VISIBLE
        notifyJs("nativeBrowserShown", currentBrowserUrl())
    }

    fun hideNativeBrowser() {
        browserLayer.visibility = View.GONE
        notifyJs("nativeBrowserHidden", "")
    }

    fun browserNavigate(url: String) {
        val target = resolveInput(url)
        val w = currentWebView() ?: run {
            browserNewTab(target)
            return
        }
        urlBar.setText(target)
        w.loadUrl(target)
    }

    fun browserBack() {
        currentWebView()?.let { if (it.canGoBack()) it.goBack() }
    }

    fun browserForward() {
        currentWebView()?.let { if (it.canGoForward()) it.goForward() }
    }

    fun browserReload() {
        currentWebView()?.reload()
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun browserNewTab(url: String) {
        val w = WebView(this)
        configureBrowserWebView(w)
        tabs.add(w)
        activeTab = tabs.lastIndex
        browserContainer.removeAllViews()
        browserContainer.addView(
            w,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        w.loadUrl(resolveInput(url))
        browserLayer.visibility = View.VISIBLE
    }

    private fun currentWebView(): WebView? =
        if (activeTab in tabs.indices) tabs[activeTab] else null

    fun currentBrowserUrl(): String =
        currentWebView()?.url ?: "https://www.google.com/"

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureBrowserWebView(w: WebView) {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true)
        val s = w.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.javaScriptCanOpenWindowsAutomatically = true
        s.setSupportMultipleWindows(true)
        s.mediaPlaybackRequiresUserGesture = true
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.cacheMode = WebSettings.LOAD_DEFAULT
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.builtInZoomControls = true
        s.displayZoomControls = false
        // Prefer a Chrome-like mobile UA so fewer sites reject "WebView"
        val chromeUa =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        s.userAgentString = chromeUa
        w.setBackgroundColor(Color.WHITE)
        w.webViewClient = SecureWebViewClient(
            onPage = { url, _ ->
                if (w === currentWebView()) {
                    urlBar.setText(url ?: "")
                }
            },
            onError = { msg ->
                Toast.makeText(this, msg ?: "Load error", Toast.LENGTH_SHORT).show()
            }
        )
        w.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (view !== currentWebView()) return
                loadProgress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                loadProgress.progress = newProgress
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request ?: return
                // Ask the user — never auto-grant camera/mic to random sites
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Permission")
                    .setMessage("This site requests: ${request.resources.joinToString()}")
                    .setPositiveButton("Allow") { _, _ ->
                        pendingWebPermission = request
                        requestAndroidPermissions(request.resources)
                    }
                    .setNegativeButton("Deny") { _, _ -> request.deny() }
                    .show()
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Location")
                    .setMessage("$origin wants your location")
                    .setPositiveButton("Allow") { _, _ ->
                        pendingGeoOrigin = origin
                        pendingGeoCallback = callback
                        requestAndroidPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
                    }
                    .setNegativeButton("Deny") { _, _ -> callback?.invoke(origin, false, false) }
                    .show()
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?
            ): Boolean {
                if (!isUserGesture) return false
                browserNewTab("about:blank")
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                transport.webView = currentWebView()
                resultMsg.sendToTarget()
                return true
            }
        }
    }

    private fun showTabPicker() {
        if (tabs.isEmpty()) {
            browserNewTab("https://www.google.com/")
            return
        }
        val labels = tabs.mapIndexed { i, w ->
            val t = w.title?.takeIf { it.isNotBlank() } ?: w.url ?: "Tab ${i + 1}"
            "${if (i == activeTab) "• " else ""}${t.take(48)}"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Tabs (${tabs.size})")
            .setItems(labels) { _, which -> switchTab(which) }
            .setNeutralButton("New tab") { _, _ -> browserNewTab("https://www.google.com/") }
            .setNegativeButton("Close tab") { _, _ -> closeActiveTab() }
            .show()
    }

    private fun switchTab(index: Int) {
        if (index !in tabs.indices) return
        activeTab = index
        browserContainer.removeAllViews()
        browserContainer.addView(
            tabs[index],
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        urlBar.setText(tabs[index].url ?: "")
    }

    private fun closeActiveTab() {
        if (activeTab !in tabs.indices) return
        val w = tabs.removeAt(activeTab)
        w.stopLoading()
        w.loadUrl("about:blank")
        w.destroy()
        if (tabs.isEmpty()) {
            activeTab = -1
            hideNativeBrowser()
            return
        }
        activeTab = activeTab.coerceAtMost(tabs.lastIndex)
        switchTab(activeTab)
    }

    fun openInChrome(url: String?) {
        val u = url?.takeIf { it.isNotBlank() } ?: currentBrowserUrl()
        if (!URLUtil.isNetworkUrl(u)) {
            Toast.makeText(this, "Not a web URL", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(u)).apply {
            // Prefer Chrome if installed
            setPackage("com.android.chrome")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
            } catch (_: Exception) {
                Toast.makeText(this, "No browser available", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun requestAndroidPermissions(webResources: Array<String>) {
        val needed = mutableListOf<String>()
        for (r in webResources) {
            when {
                r.contains("VIDEO", true) || r.contains("CAMERA", true) ->
                    needed += Manifest.permission.CAMERA
                r.contains("AUDIO", true) || r.contains("MICROPHONE", true) ->
                    needed += Manifest.permission.RECORD_AUDIO
                r.contains("LOCATION", true) || r == Manifest.permission.ACCESS_FINE_LOCATION ->
                    needed += Manifest.permission.ACCESS_FINE_LOCATION
            }
        }
        if (needed.isEmpty()) {
            pendingWebPermission?.grant(pendingWebPermission?.resources)
            pendingWebPermission = null
            return
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }.distinct()
        if (missing.isEmpty()) {
            pendingWebPermission?.grant(pendingWebPermission?.resources)
            pendingWebPermission = null
            pendingGeoCallback?.invoke(pendingGeoOrigin, true, false)
            pendingGeoCallback = null
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun notifyJs(event: String, detail: String) {
        val safe = detail.replace("\\", "\\\\").replace("'", "\\'")
        vrWebView.evaluateJavascript(
            "window.dispatchEvent(new CustomEvent('skvision-native',{detail:{event:'$event',url:'$safe'}}));",
            null
        )
    }

    override fun onPause() {
        super.onPause()
        vrWebView.onPause()
        currentWebView()?.onPause()
    }

    private fun wireNotificationSink() {
        SkNotificationListener.eventSink = { event, detail ->
            runOnUiThread {
                val b64 = Base64.encodeToString(detail.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                vrWebView.evaluateJavascript(
                    "(function(){try{var p=atob('$b64');window.dispatchEvent(new CustomEvent('skvision-native',{detail:{event:'$event',payload:p}}));}catch(e){}})();",
                    null
                )
            }
        }
    }

    override fun onResume() {
        wireNotificationSink()

        super.onResume()
        vrWebView.onResume()
        currentWebView()?.onResume()
        hideSystemUi()
    }


    // ---- Phase 4 / 12.4.7: multi-slot live browsers (VirtualDisplay → JPEG → JS) ----

    private fun ensurePanelEngine(slot: String): BrowserPanelEngine {
        panelEngines[slot]?.let { return it }
        val eng = BrowserPanelEngine(
            applicationContext,
            onFrameJpegBase64 = { b64 ->
                lastFrameBySlot[slot] = b64
                if (slot == activeBrowserSlot || panelEngines.size == 1) {
                    pushFrameToJs(b64)
                }
                pushSlotFrameToJs(slot)
            },
            onState = { event, detail -> pushStateToJs(event, "$slot|$detail") },
            slotId = slot,
            viewWidth = 1280,
            viewHeight = 720
        )
        panelEngines[slot] = eng
        panelEngine = eng
        return eng
    }

    fun openPanelBrowser(url: String) {
        openPanelBrowserSlot(activeBrowserSlot, url)
    }

    fun openPanelBrowserSlot(slot: String, url: String) {
        activeBrowserSlot = slot
        val eng = ensurePanelEngine(slot)
        eng.start(url)
        panelEngine = eng
    }

    fun closePanelBrowser() {
        closePanelBrowserSlot(activeBrowserSlot)
    }

    fun closePanelBrowserSlot(slot: String) {
        panelEngines.remove(slot)?.stop()
        lastFrameBySlot.remove(slot)
        if (activeBrowserSlot == slot) {
            activeBrowserSlot = panelEngines.keys.firstOrNull() ?: "monC"
            panelEngine = panelEngines[activeBrowserSlot]
        }
        if (panelEngines.isEmpty()) {
            panelEngine = null
            vrWebView.evaluateJavascript(
                "window.dispatchEvent(new CustomEvent('skvision-native',{detail:{event:'panelBrowserStopped'}}));",
                null
            )
        }
    }

    fun panelNavigate(url: String) {
        val e = panelEngines[activeBrowserSlot]
        if (e == null || !e.isRunning) openPanelBrowserSlot(activeBrowserSlot, url)
        else e.navigate(url)
    }

    fun panelBack() { panelEngines[activeBrowserSlot]?.goBack() }
    fun panelForward() { panelEngines[activeBrowserSlot]?.goForward() }
    fun panelReload() { panelEngines[activeBrowserSlot]?.reload() }
    fun panelCurrentUrl(): String = panelEngines[activeBrowserSlot]?.currentUrl() ?: ""

    fun setActiveBrowserSlot(slot: String) {
        activeBrowserSlot = slot
        panelEngine = panelEngines[slot]
    }

    fun panelPointer(action: String, nx: Float, ny: Float) {
        val e = panelEngines[activeBrowserSlot] ?: panelEngine ?: return

        val x = nx * e.viewportWidth
        val y = ny * e.viewportHeight
        e.injectPointer(action, x, y)
    }

    fun panelPointer2(action: String, nx: Float, ny: Float) {
        val e = panelEngines[activeBrowserSlot] ?: panelEngine ?: return
        val x = nx * e.viewportWidth
        val y = ny * e.viewportHeight
        e.injectPointer2(action, x, y)
    }

    fun panelScroll(dx: Float, dy: Float) {
        panelEngines[activeBrowserSlot]?.injectScroll(dx, dy)
    }

    fun panelEndScroll() {
        panelEngines[activeBrowserSlot]?.endScrollGesture()
    }

    fun panelTypeText(text: String) {
        panelEngines[activeBrowserSlot]?.injectText(text)
    }

    fun setPanelPerfMode(mode: Int) {
        panelEngines.values.forEach { it.setPerfMode(mode) }
    }

    fun panelFrameStats(): String = panelEngines[activeBrowserSlot]?.frameStats() ?: ""

    private fun pushFrameToJs(b64: String) {
        lastPanelFrameB64 = b64
        vrWebView.post {
            vrWebView.evaluateJavascript(
                "window.dispatchEvent(new CustomEvent('skvision-frame'));",
                null
            )
        }
    }

    private fun pushSlotFrameToJs(slot: String) {
        vrWebView.post {
            vrWebView.evaluateJavascript(
                "window.dispatchEvent(new CustomEvent('skvision-frame-slot',{detail:{slot:'$slot'}}));",
                null
            )
        }
    }

    fun latestPanelFrameB64(): String = lastPanelFrameB64

    fun latestPanelFrameB64(slot: String): String =
        lastFrameBySlot[slot] ?: if (slot == activeBrowserSlot) lastPanelFrameB64 else ""

    fun thermalStatus(): String {
        return try {
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                val pm = getSystemService(POWER_SERVICE) as android.os.PowerManager
                when (pm.currentThermalStatus) {
                    android.os.PowerManager.THERMAL_STATUS_NONE -> "none"
                    android.os.PowerManager.THERMAL_STATUS_LIGHT -> "light"
                    android.os.PowerManager.THERMAL_STATUS_MODERATE -> "moderate"
                    android.os.PowerManager.THERMAL_STATUS_SEVERE -> "severe"
                    android.os.PowerManager.THERMAL_STATUS_CRITICAL -> "critical"
                    android.os.PowerManager.THERMAL_STATUS_EMERGENCY -> "emergency"
                    android.os.PowerManager.THERMAL_STATUS_SHUTDOWN -> "shutdown"
                    else -> "unknown"
                }
            } else "unsupported"
        } catch (e: Exception) {
            "error"
        }
    }

    private fun pushStateToJs(event: String, detail: String) {
        val safe = detail.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ")
        val script =
            "window.dispatchEvent(new CustomEvent('skvision-native',{detail:{event:'$event',url:'$safe'}}));"
        vrWebView.post {
            vrWebView.evaluateJavascript(script, null)
        }
    }


    override fun onDestroy() {
        sparkAI?.shutdown()
        sparkAI = null
        panelEngines.values.forEach { it.stop() }
        panelEngines.clear()
        panelEngine = null
        tabs.forEach {
            it.stopLoading()
            it.destroy()
        }
        tabs.clear()
        vrWebView.destroy()
        super.onDestroy()
    }


    fun sparkListen() {
        // Permission requested through existing flow if needed
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 9911)
            return
        }
        sparkAI?.startListening()
    }

    fun sparkStop() {
        sparkAI?.stopListening()
    }

    fun sparkManualHtml(): String = sparkAI?.manualHtml() ?: ""

    fun sparkCommandCount(): Int = sparkAI?.commandCount() ?: 0

    fun sparkSttAvailable(): Boolean = sparkAI?.isSttAvailable() == true


    fun setInputDiag(on: Boolean) {
        panelEngine?.setInputDiag(on)
    }

    fun inputDiagSnapshot(): String = panelEngine?.inputDiagSnapshot() ?: "engine=null"

    fun notificationAccessEnabled(): Boolean = SkNotificationListener.isEnabled(this)

    fun openNotificationAccessSettings() {
        SkNotificationListener.openSettings(this)
    }

    fun dismissNotificationKey(key: String) {
        SkNotificationListener.instance?.dismissKey(key)
    }

    fun activeNotificationsJson(): String =
        SkNotificationListener.instance?.activeJson() ?: "[]"

    private fun ensureMusicService() {
        try {
            val i = Intent(this, MusicPlaybackService::class.java)
            startService(i)
            bindService(i, musicConn, Context.BIND_AUTO_CREATE)
        } catch (_: Exception) {}
    }

    fun musicScan(force: Boolean): String {
        requestMusicPerms()
        return MusicLibrary.tracksJson(this, force)
    }
    fun musicPlay(id: String?): String {
        ensureMusicService()
        val longId = id?.toLongOrNull() ?: return """{"ok":false}"""
        musicService?.playTrack(longId)
        // service may not be bound yet — start with intent
        if (musicService == null) {
            val i = Intent(this, MusicPlaybackService::class.java)
            startService(i)
            // retry shortly via bound path
            android.os.Handler(mainLooper).postDelayed({
                musicService?.playTrack(longId)
            }, 400)
        }
        return musicService?.stateJson() ?: """{"ok":true,"pending":true,"id":$longId}"""
    }
    fun musicPause(): String { musicService?.pause(); return musicState() }
    fun musicResume(): String { musicService?.play(); return musicState() }
    fun musicNext(): String { musicService?.next(); return musicState() }
    fun musicPrev(): String { musicService?.previous(); return musicState() }
    fun musicSeek(ms: Long): String { musicService?.seek(ms); return musicState() }
    fun musicState(): String = musicService?.stateJson() ?: """{"playing":false,"id":-1}"""
    fun musicSetQueue(idsJson: String?, startIndex: Int): String {
        try {
            val arr = org.json.JSONArray(idsJson ?: "[]")
            val ids = (0 until arr.length()).mapNotNull { arr.optLong(it, -1).takeIf { v -> v >= 0 } }
            musicService?.setQueue(ids, startIndex)
            return """{"ok":true}"""
        } catch (e: Exception) {
            return """{"ok":false}"""
        }
    }
    fun musicShuffle(on: Boolean): String { musicService?.setShuffle(on); return musicState() }
    fun musicRepeat(mode: Int): String { musicService?.setRepeat(mode); return musicState() }
    fun musicRequestPermission(): String {
        requestMusicPerms()
        return """{"ok":true}"""
    }
    private fun requestMusicPerms() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                if (checkSelfPermission(android.Manifest.permission.READ_MEDIA_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(android.Manifest.permission.READ_MEDIA_AUDIO), 991)
                }
            } else if (android.os.Build.VERSION.SDK_INT >= 23) {
                if (checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), 991)
                }
            }
        } catch (_: Exception) {}
    }

    fun filesList(path: String?): String = FileManagerBridge.listDir(this, path)
    fun filesMkdir(path: String?, name: String?): String =
        FileManagerBridge.mkdir(path ?: "", name ?: "New Folder")
    fun filesRename(path: String?, newName: String?): String =
        FileManagerBridge.rename(path ?: "", newName ?: "renamed")
    fun filesDelete(path: String?): String = FileManagerBridge.delete(path ?: "")
    fun filesCopy(src: String?, destDir: String?): String =
        FileManagerBridge.copy(src ?: "", destDir ?: "")
    fun filesMove(src: String?, destDir: String?): String =
        FileManagerBridge.move(src ?: "", destDir ?: "")
    fun filesProps(path: String?): String = FileManagerBridge.props(path ?: "")
    fun filesSearch(root: String?, query: String?): String =
        FileManagerBridge.search(root ?: "", query ?: "")


    fun agentPageSnapshot(slot: String?): String {
        val s = slot ?: activeBrowserSlot
        val eng = panelEngines[s] ?: panelEngine ?: return """{"ok":false,"error":"no-engine"}"""
        // Async snapshot is complex; use synchronous evaluate via BrowserPanelEngine helper if available
        return eng.evaluateSnapshotJs()
    }
    fun agentClickNamed(slot: String?, name: String?): String {
        val s = slot ?: activeBrowserSlot
        val eng = panelEngines[s] ?: panelEngine ?: return """{"ok":false}"""
        return eng.clickNamed(name ?: "")
    }
    fun agentStop(): String {
        sparkAI?.stopAgent()
        return """{"ok":true}"""
    }

    private var vrModeActive = false

    fun setVrMode(enabled: Boolean) {
        runOnUiThread {
            vrModeActive = enabled
            try {
                requestedOrientation = if (enabled) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                }
            } catch (_: Exception) {}
            try {
                if (enabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    @Suppress("DEPRECATION")
                    window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                    hideSystemUiImmersive()
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    @Suppress("DEPRECATION")
                    window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                    showSystemUi()
                }
            } catch (_: Exception) {}
            // Notify WebView after layout settles
            window.decorView.postDelayed({
                try {
                    vrWebView.evaluateJavascript(
                        "window.dispatchEvent(new CustomEvent('skvision-native',{detail:{event:'vr-orientation',landscape:" +
                            isLandscapeNow() + "}}));",
                        null
                    )
                } catch (_: Exception) {}
            }, 250)
            window.decorView.postDelayed({
                try {
                    vrWebView.evaluateJavascript(
                        "window.dispatchEvent(new CustomEvent('skvision-native',{detail:{event:'vr-orientation',landscape:" +
                            isLandscapeNow() + "}}));",
                        null
                    )
                } catch (_: Exception) {}
            }, 600)
        }
    }

    fun isLandscapeNow(): Boolean {
        val dm = resources.displayMetrics
        return dm.widthPixels >= dm.heightPixels
    }

    private fun hideSystemUiImmersive() {
        try {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                    or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        } catch (_: Exception) {}
    }

    private fun showSystemUi() {
        try {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_VISIBLE
        } catch (_: Exception) {}
    }


    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && vrModeActive) hideSystemUiImmersive()
    }
}
