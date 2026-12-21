package com.skvision.app

import com.skvision.app.ai.agent.PageReader

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import android.view.MotionEvent
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.View
import android.view.InputDevice
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * Live Chromium WebView on VirtualDisplay → ImageReader → JPEG → VR panel canvas.
 *
 * Phase 6 coordinate contract:
 * - VirtualDisplay 1280×720 at 160 DPI ⇒ density 1.0
 * - WebView layout exactly WIDTH×HEIGHT CSS/view pixels
 * - Touch nx,ny ∈ [0,1] → x=nx*WIDTH, y=ny*HEIGHT
 */
class BrowserPanelEngine(
    private val appContext: Context,
    private val onFrameJpegBase64: (String) -> Unit,
    private val onState: (event: String, detail: String) -> Unit,
    /** Phase 12.4.7: unique id for multi-instance (monC / monL / monR) */
    private val slotId: String = "default",
    private val viewWidth: Int = WIDTH,
    private val viewHeight: Int = HEIGHT
) {
    companion object {
        private const val TAG = "BrowserPanelEngine"
        const val WIDTH = 1280
        const val HEIGHT = 720
        private const val DPI = 160
        private const val DEFAULT_FRAME_INTERVAL_MS = 33L
        private const val DEFAULT_JPEG_QUALITY = 55
    }

    @Volatile private var minFrameIntervalMs = DEFAULT_FRAME_INTERVAL_MS
    @Volatile private var jpegQuality = DEFAULT_JPEG_QUALITY
    @Volatile private var frameSeq = 0L
    @Volatile private var droppedStale = 0L

    private val mainHandler = Handler(Looper.getMainLooper())
    private var renderThread: HandlerThread? = null
    private var renderHandler: Handler? = null
    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: BrowserPresentation? = null
    private var webView: WebView? = null
    private var lastFrameSentAt = 0L
    private var running = false
    private val reusableBitmap by lazy { Bitmap.createBitmap(viewWidth, viewHeight, Bitmap.Config.ARGB_8888) }
    private val jpegBuf = ByteArrayOutputStream(192 * 1024)

    private var gestureDownTime = 0L
    private var lastX = WIDTH / 2f
    private var lastY = HEIGHT / 2f
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private val recentMoves = ArrayList<LongArray>(16)
    private var pointer2Active = false

    /** Phase 10.3.2 input diagnostics (toggle via setInputDiag) */
    @Volatile var inputDiagEnabled = false
    @Volatile var diagDispatch = 0L
    @Volatile var diagDown = 0L
    @Volatile var diagMove = 0L
    @Volatile var diagUp = 0L
    @Volatile var diagCancel = 0L
    @Volatile var diagLastAction = ""
    @Volatile var diagLastXY = ""
    @Volatile var diagLastUrl = ""
    @Volatile var diagTouchReceived = 0L
    @Volatile var diagLastDrop = ""

    val isRunning: Boolean get() = running
    val viewportWidth: Int get() = viewWidth
    val viewportHeight: Int get() = viewHeight

    fun currentUrl(): String = webView?.url ?: ""
    fun canGoBack(): Boolean = webView?.canGoBack() == true
    fun canGoForward(): Boolean = webView?.canGoForward() == true

    @SuppressLint("SetJavaScriptEnabled")
    fun start(initialUrl: String = "https://www.google.com/") {
        if (running) {
            navigate(initialUrl)
            return
        }
        running = true
        val thread = HandlerThread("skv-frames-$slotId").also { it.start() }
        renderThread = thread
        renderHandler = Handler(thread.looper)
        mainHandler.post {
            try {
                val w = viewWidth
                val h = viewHeight
                val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
                imageReader = reader
                reader.setOnImageAvailableListener({ r -> onImageAvailable(r) }, renderHandler)
                val dm = appContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
                val vd = dm.createVirtualDisplay(
                    "skv-browser-$slotId", w, h, DPI, reader.surface,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
                )
                virtualDisplay = vd
                val pres = BrowserPresentation(appContext, vd.display)
                presentation = pres
                pres.show()
                webView = pres.webView
                configureWebView(pres.webView)
                pres.webView.loadUrl(initialUrl)
                onState("started", initialUrl)
                Log.i(TAG, "browser slot=$slotId ${viewWidth}x${viewHeight} dpi=$DPI")
            } catch (e: Exception) {
                Log.e(TAG, "start failed", e)
                onState("error", e.message ?: "start failed")
                stop()
            }
        }
    }

    fun stop() {
        running = false
        mainHandler.post {
            try { presentation?.dismiss() } catch (_: Exception) {}
            presentation = null
            webView = null
            try { virtualDisplay?.release() } catch (_: Exception) {}
            virtualDisplay = null
            try { imageReader?.close() } catch (_: Exception) {}
            imageReader = null
        }
        renderThread?.quitSafely()
        renderThread = null
        renderHandler = null
        onState("stopped", "")
    }

    fun navigate(url: String) {
        mainHandler.post {
            webView?.loadUrl(url)
            webView?.requestFocus()
        }
    }

    fun goBack() { mainHandler.post { webView?.let { if (it.canGoBack()) it.goBack() } } }
    fun goForward() { mainHandler.post { webView?.let { if (it.canGoForward()) it.goForward() } } }
    fun reload() { mainHandler.post { webView?.reload() } }

    /**
     * 0 = quality (~30fps, q70), 1 = balanced (~20fps, q55), 2 = performance (~12fps, q40)
     */
    fun setPerfMode(mode: Int) {
        when (mode) {
            0 -> { minFrameIntervalMs = 40L; jpegQuality = 65 }
            2 -> { minFrameIntervalMs = 90L; jpegQuality = 38 }
            else -> { minFrameIntervalMs = 55L; jpegQuality = 50 }
        }
        Log.i(TAG, "perfMode=$mode interval=${minFrameIntervalMs}ms q=$jpegQuality")
    }

    fun frameStats(): String = "seq=$frameSeq,drop=$droppedStale,q=$jpegQuality,iv=$minFrameIntervalMs"


    fun injectPointer(actionName: String, x: Float, y: Float) {
        val w = webView ?: return
        val cx = min(WIDTH - 1f, max(0f, x))
        val cy = min(HEIGHT - 1f, max(0f, y))
        val action = when (actionName.lowercase()) {
            "down" -> MotionEvent.ACTION_DOWN
            "move" -> MotionEvent.ACTION_MOVE
            "cancel" -> MotionEvent.ACTION_CANCEL
            else -> MotionEvent.ACTION_UP
        }
        mainHandler.post {
            w.requestFocus()
            val now = SystemClock.uptimeMillis()
            when (action) {
                MotionEvent.ACTION_DOWN -> {
                    gestureDownTime = now
                    downX = cx; downY = cy; moved = false
                    recentMoves.clear()
                    recentMoves.add(longArrayOf(now, (cx * 1000).toLong(), (cy * 1000).toLong()))
                }
                MotionEvent.ACTION_MOVE -> {
                    if (gestureDownTime == 0L) gestureDownTime = now
                    if (kotlin.math.hypot((cx - downX).toDouble(), (cy - downY).toDouble()) > 8.0) moved = true
                    recentMoves.add(longArrayOf(now, (cx * 1000).toLong(), (cy * 1000).toLong()))
                    if (recentMoves.size > 12) recentMoves.removeAt(0)
                }
            }
            if (gestureDownTime == 0L) gestureDownTime = now
            dispatchFinger(w, action, cx, cy, now)
            lastX = cx; lastY = cy
            if (action == MotionEvent.ACTION_UP) {
                if (!moved) clickDomAt(cx, cy) else flingFromHistory(w)
                gestureDownTime = 0L
                pointer2Active = false
            }
            if (action == MotionEvent.ACTION_CANCEL) {
                gestureDownTime = 0L
                pointer2Active = false
            }
        }
    }

    fun injectPointer2(actionName: String, x: Float, y: Float) {
        val w = webView ?: return
        val cx = min(WIDTH - 1f, max(0f, x))
        val cy = min(HEIGHT - 1f, max(0f, y))
        mainHandler.post {
            val now = SystemClock.uptimeMillis()
            if (gestureDownTime == 0L) gestureDownTime = now
            val action = when (actionName.lowercase()) {
                "down" -> {
                    pointer2Active = true
                    MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
                }
                "move" -> MotionEvent.ACTION_MOVE
                "cancel" -> {
                    pointer2Active = false
                    MotionEvent.ACTION_CANCEL
                }
                else -> {
                    pointer2Active = false
                    MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
                }
            }
            val count = if (actionName == "up" || actionName == "cancel") 2 else 2
            val props = Array(2) { i ->
                MotionEvent.PointerProperties().apply {
                    id = i
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            }
            val coords = Array(2) { i ->
                MotionEvent.PointerCoords().apply {
                    if (i == 0) { this.x = lastX; this.y = lastY } else { this.x = cx; this.y = cy }
                    pressure = 1f; size = 0.2f
                }
            }
            val ev = MotionEvent.obtain(
                gestureDownTime, now, action, count, props, coords,
                0, 0, 1f, 1f, 0, 0, 0, 0
            )
            try { w.dispatchTouchEvent(ev) } finally { ev.recycle() }
        }
    }

    /**
     * Phase 10.3.3: scroll is finger-drag only (MOVE). Do not also scrollBy —
     * that double-applied motion and felt jumpy/hard to control.
     */
    fun injectScroll(dx: Float, dy: Float) {
        val w = webView ?: return
        mainHandler.post {
            val now = SystemClock.uptimeMillis()
            if (gestureDownTime == 0L) {
                gestureDownTime = now
                dispatchFinger(w, MotionEvent.ACTION_DOWN, lastX, lastY, now)
            }
            lastX = min(WIDTH - 1f, max(0f, lastX + dx))
            lastY = min(HEIGHT - 1f, max(0f, lastY + dy))
            dispatchFinger(w, MotionEvent.ACTION_MOVE, lastX, lastY, now)
        }
    }

    fun endScrollGesture() {
        val w = webView ?: return
        mainHandler.post {
            if (gestureDownTime == 0L) return@post
            val now = SystemClock.uptimeMillis()
            dispatchFinger(w, MotionEvent.ACTION_UP, lastX, lastY, now)
            flingFromHistory(w)
            gestureDownTime = 0L
        }
    }

    fun injectText(text: String) {
        val w = webView ?: return
        mainHandler.post {
            w.requestFocus()
            try {
                val ic = w.onCreateInputConnection(EditorInfo())
                if (ic != null) {
                    when {
                        text == "\b" || text == "\u0008" -> {
                            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
                            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
                        }
                        text == "\n" || text == "\r" -> {
                            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
                        }
                        else -> ic.commitText(text, 1)
                    }
                    if (inputDiagEnabled) Log.i(TAG, "injectText via InputConnection len=${text.length}")
                    return@post
                }
            } catch (e: Exception) {
                Log.w(TAG, "InputConnection failed", e)
            }
            // Fallback: KeyEvent for specials, JS for plain (last resort)
            when {
                text == "\b" || text == "\u0008" -> {
                    w.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
                    w.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
                }
                text == "\n" || text == "\r" -> {
                    w.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                    w.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
                }
                else -> {
                    val payload = org.json.JSONObject.quote(text)
                    w.evaluateJavascript(
                        "(function(t){var el=document.activeElement;if(!el)return'no';" +
                        "if(el.isContentEditable){document.execCommand('insertText',false,t);return'ce';}" +
                        "if('value' in el){var s=el.selectionStart||el.value.length,e=el.selectionEnd||s;" +
                        "el.value=el.value.slice(0,s)+t+el.value.slice(e);try{el.selectionStart=el.selectionEnd=s+t.length}catch(x){}" +
                        "el.dispatchEvent(new InputEvent('input',{bubbles:true,data:t,inputType:'insertText'}));return'val'}return'?'})($payload);",
                        null
                    )
                }
            }
        }
    }

    private fun clickDomAt(x: Float, y: Float) {
        val w = webView ?: return
        // Secondary assist: focus form fields after a real MotionEvent tap
        w.evaluateJavascript(
            """
            (function(x,y){
              var el = document.elementFromPoint(x,y);
              if(!el) return 'miss';
              var t = el.closest('input,textarea,button,a,select,[contenteditable],[role=button],[role=option],[role=listitem],li,ytm-app,[tabindex]') || el;
              try { t.scrollIntoView({block:'nearest',inline:'nearest'}); } catch(e){}
              try { t.focus({preventScroll:true}); } catch(e){ try{t.focus();}catch(e2){} }
              var tag = (t.tagName||'').toLowerCase();
              var isField = tag==='input'||tag==='textarea'||!!t.isContentEditable;
              return (isField?'field:':'hit:')+(t.tagName||'');
            })(${x.toInt()},${y.toInt()});
            """.trimIndent()
        ) { result ->
            if (result != null && result.contains("field")) {
                onState("input-focus", "1")
            }
        }
    }

    private fun flingFromHistory(w: WebView) {
        if (recentMoves.size < 2) return
        val a = recentMoves[recentMoves.size - 2]
        val b = recentMoves[recentMoves.size - 1]
        val dt = (b[0] - a[0]).coerceAtLeast(1L)
        val vx = ((b[1] - a[1]) / 1000f) / (dt / 1000f)
        val vy = ((b[2] - a[2]) / 1000f) / (dt / 1000f)
        try {
            w.flingScroll((-vx * 0.4f).toInt(), (-vy * 0.4f).toInt())
        } catch (_: Exception) {
        }
    }

    /**
     * Phase 10.3.2: ONE authoritative dispatch path.
     * Presentation window decorView owns root → WebView. Do not multi-dispatch.
     */
    private fun dispatchFinger(w: WebView, action: Int, x: Float, y: Float, now: Long) {
        val props = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_FINGER
        })
        val coords = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = x; this.y = y; pressure = 1f; size = 0.25f
        })
        val downTime = if (gestureDownTime != 0L) gestureDownTime else now
        val ev = MotionEvent.obtain(
            downTime, now, action, 1, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        try {
            val target = presentation?.window?.decorView
            val delivered = if (target != null) {
                target.dispatchTouchEvent(ev)
            } else {
                // Presentation not ready — single fallback to WebView only
                diagLastDrop = "no-presentation-decor"
                w.dispatchTouchEvent(ev)
            }
            diagDispatch++
            when (action) {
                MotionEvent.ACTION_DOWN -> diagDown++
                MotionEvent.ACTION_MOVE -> diagMove++
                MotionEvent.ACTION_UP -> diagUp++
                MotionEvent.ACTION_CANCEL -> diagCancel++
            }
            diagLastAction = when (action) {
                MotionEvent.ACTION_DOWN -> "DOWN"
                MotionEvent.ACTION_MOVE -> "MOVE"
                MotionEvent.ACTION_UP -> "UP"
                MotionEvent.ACTION_CANCEL -> "CANCEL"
                else -> action.toString()
            }
            diagLastXY = "${x.toInt()},${y.toInt()}"
            diagLastUrl = w.url ?: ""
            if (inputDiagEnabled) {
                Log.i(TAG, "INPUT $diagLastAction xy=$diagLastXY delivered=$delivered url=$diagLastUrl")
            }
        } finally {
            ev.recycle()
        }
    }

    fun setInputDiag(enabled: Boolean) {
        inputDiagEnabled = enabled
        if (!enabled) return
        Log.i(TAG, "input diag ON vw=${webView?.width}x${webView?.height} running=$running")
    }

    fun inputDiagSnapshot(): String {
        val w = webView
        return "disp=$diagDispatch dn=$diagDown mv=$diagMove up=$diagUp can=$diagCancel " +
            "touchRx=$diagTouchReceived act=$diagLastAction xy=$diagLastXY " +
            "wv=${w?.width ?: 0}x${w?.height ?: 0} url=${(w?.url ?: "").take(60)} drop=$diagLastDrop"
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(w: WebView) {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true)
        val s = w.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.javaScriptCanOpenWindowsAutomatically = true
        s.mediaPlaybackRequiresUserGesture = false
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.setSupportZoom(true)
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        s.userAgentString =
            "Mozilla/5.0 (Linux; Android 12; POCO X3 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        w.isFocusable = true
        w.isFocusableInTouchMode = true
        w.isClickable = true
        w.isLongClickable = true
        w.setBackgroundColor(Color.WHITE)
        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                onState("url", url ?: "")
                view?.requestFocus()
            }
        }
        w.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onState("progress", newProgress.toString())
            }
        }
        // Count touches that actually reach the WebView (diagnostic)
        w.setOnTouchListener { _, event ->
            diagTouchReceived++
            if (inputDiagEnabled) {
                Log.i(TAG, "WebView.onTouch action=${event.actionMasked} x=${event.x} y=${event.y}")
            }
            false // do not consume — WebView handles the event
        }
    }

    private fun onImageAvailable(reader: ImageReader) {
        var image: Image? = null
        try {
            image = reader.acquireLatestImage() ?: return
            val now = SystemClock.elapsedRealtime()
            if (now - lastFrameSentAt < minFrameIntervalMs) {
                // Drop stale unread frame — keep only latest
                return
            }
            lastFrameSentAt = now
            val plane = image.planes[0]
            val buf: ByteBuffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * WIDTH
            if (rowPadding == 0 && pixelStride == 4) {
                reusableBitmap.copyPixelsFromBuffer(buf)
            } else {
                val tmp = Bitmap.createBitmap(WIDTH + rowPadding / pixelStride, HEIGHT, Bitmap.Config.ARGB_8888)
                tmp.copyPixelsFromBuffer(buf)
                Canvas(reusableBitmap).drawBitmap(tmp, 0f, 0f, null)
                tmp.recycle()
            }
            jpegBuf.reset()
            reusableBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, jpegBuf)
            frameSeq++
            onFrameJpegBase64(Base64.encodeToString(jpegBuf.toByteArray(), Base64.NO_WRAP))
        } catch (e: Exception) {
            Log.w(TAG, "frame encode failed", e)
        } finally {
            try { image?.close() } catch (_: Exception) {}
        }
    }

    private class BrowserPresentation(outer: Context, display: android.view.Display) :
        Presentation(outer, display) {
        lateinit var webView: WebView
            private set
        lateinit var root: FrameLayout
            private set

        @SuppressLint("SetJavaScriptEnabled")
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            // Use Presentation context so WebView is bound to this display
            val ctx = context
            root = FrameLayout(ctx)
            webView = WebView(ctx)
            webView.layoutParams = FrameLayout.LayoutParams(WIDTH, HEIGHT)
            root.addView(webView)
            setContentView(root)
            window?.setLayout(WIDTH, HEIGHT)
            webView.measure(
                View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY)
            )
            webView.layout(0, 0, WIDTH, HEIGHT)
        }
    }

    fun evaluateSnapshotJs(): String {
        val w = webView ?: return "{\"ok\":false,\"error\":\"no-webview\"}"
        val latch = java.util.concurrent.CountDownLatch(1)
        val box = arrayOf("{\"ok\":false}")
        mainHandler.post {
            try {
                w.evaluateJavascript(PageReader.SNAPSHOT_JS) { result ->
                    var r = result ?: "null"
                    if (r.length >= 2 && r.first() == '"' && r.last() == '"') {
                        try {
                            r = org.json.JSONArray("[$r]").getString(0)
                        } catch (_: Exception) {
                            r = r.substring(1, r.length - 1)
                        }
                    }
                    box[0] = r
                    latch.countDown()
                }
            } catch (e: Exception) {
                box[0] = "{\"ok\":false,\"error\":\"eval\"}"
                latch.countDown()
            }
        }
        latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
        return box[0]
    }

    fun clickNamed(name: String): String {
        val w = webView ?: return "no-webview"
        val safe = org.json.JSONObject.quote(name)
        val js = PageReader.CLICK_BY_NAME_JS_TEMPLATE.format(safe)
        val latch = java.util.concurrent.CountDownLatch(1)
        val box = arrayOf("pending")
        mainHandler.post {
            try {
                w.evaluateJavascript(js) { result ->
                    box[0] = result?.trim('"') ?: "null"
                    latch.countDown()
                }
            } catch (e: Exception) {
                box[0] = "error"
                latch.countDown()
            }
        }
        latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
        return box[0]
    }
}
