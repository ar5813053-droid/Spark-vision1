package com.skvision.app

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
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import android.view.MotionEvent
import android.view.Surface
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * Live Chromium WebView → VirtualDisplay → ImageReader frames → JPEG base64 → JS canvas
 * on the existing SK Vision floating browser panel.
 *
 * Why not SurfaceTexture → WebGL OES external texture?
 * The Three.js app runs *inside* a Chromium WebView. That WebGL context cannot import an
 * Android SurfaceTexture. Zero-copy GPU sharing would require a native OpenGL compositor
 * that replaces the WebView-hosted frontend. This engine keeps the existing architecture
 * and delivers live interactive pages into the CSS3D panel via throttled frame transfer.
 *
 * Prototype resolution: 1280×720 (configurable).
 */
class BrowserPanelEngine(
    private val appContext: Context,
    private val onFrameJpegBase64: (String) -> Unit,
    private val onState: (event: String, detail: String) -> Unit
) {
    companion object {
        private const val TAG = "BrowserPanelEngine"
        const val WIDTH = 1280
        const val HEIGHT = 720
        private const val DPI = 240
        /** Target delivery rate to JS (device will clamp under load). */
        private const val MIN_FRAME_INTERVAL_MS = 66L // ~15 fps prototype
        private const val JPEG_QUALITY = 55
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var renderThread: HandlerThread? = null
    private var renderHandler: Handler? = null

    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: BrowserPresentation? = null
    private var webView: WebView? = null

    private var lastFrameSentAt = 0L
    private var running = false
    private val reusableBitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    private val jpegBuf = ByteArrayOutputStream(128 * 1024)

    val isRunning: Boolean get() = running
    val viewportWidth: Int get() = WIDTH
    val viewportHeight: Int get() = HEIGHT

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
        val thread = HandlerThread("skv-browser-frames").also { it.start() }
        renderThread = thread
        renderHandler = Handler(thread.looper)

        mainHandler.post {
            try {
                val reader = ImageReader.newInstance(WIDTH, HEIGHT, PixelFormat.RGBA_8888, 3)
                imageReader = reader
                reader.setOnImageAvailableListener({ r -> onImageAvailable(r) }, renderHandler)

                val dm = appContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
                val vd = dm.createVirtualDisplay(
                    "skv-browser",
                    WIDTH,
                    HEIGHT,
                    DPI,
                    reader.surface,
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
                Log.i(TAG, "VirtualDisplay browser started ${WIDTH}x${HEIGHT}")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start browser panel engine", e)
                onState("error", e.message ?: "start failed")
                stop()
            }
        }
    }

    fun stop() {
        running = false
        mainHandler.post {
            try {
                presentation?.dismiss()
            } catch (_: Exception) {
            }
            presentation = null
            webView = null
            try {
                virtualDisplay?.release()
            } catch (_: Exception) {
            }
            virtualDisplay = null
            try {
                imageReader?.close()
            } catch (_: Exception) {
            }
            imageReader = null
        }
        renderThread?.quitSafely()
        renderThread = null
        renderHandler = null
        onState("stopped", "")
    }

    fun navigate(url: String) {
        mainHandler.post { webView?.loadUrl(url) }
    }

    fun goBack() {
        mainHandler.post { webView?.let { if (it.canGoBack()) it.goBack() } }
    }

    fun goForward() {
        mainHandler.post { webView?.let { if (it.canGoForward()) it.goForward() } }
    }

    fun reload() {
        mainHandler.post { webView?.reload() }
    }

    /** Shared down-time so MOVE/UP continue the same gesture as DOWN. */
    private var gestureDownTime = 0L
    private var lastInjectX = WIDTH / 2f
    private var lastInjectY = HEIGHT / 2f
    private var scrolling = false

    /**
     * Inject a touch event. Coordinates are in WebView CSS pixels (0..WIDTH, 0..HEIGHT).
     * action: MotionEvent.ACTION_* constants.
     */
    fun injectPointer(action: Int, x: Float, y: Float) {
        val w = webView ?: return
        val cx = min(WIDTH - 1f, max(0f, x))
        val cy = min(HEIGHT - 1f, max(0f, y))
        mainHandler.post {
            val now = SystemClock.uptimeMillis()
            when (action) {
                MotionEvent.ACTION_DOWN -> {
                    gestureDownTime = now
                    scrolling = false
                }
                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (gestureDownTime == 0L) gestureDownTime = now
                }
            }
            val ev = MotionEvent.obtain(gestureDownTime, now, action, cx, cy, 0)
            try {
                w.dispatchTouchEvent(ev)
            } finally {
                ev.recycle()
            }
            lastInjectX = cx
            lastInjectY = cy
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                gestureDownTime = 0L
                scrolling = false
            }
        }
    }

    fun injectScroll(dx: Float, dy: Float) {
        val w = webView ?: return
        mainHandler.post {
            // Prefer continuous drag scroll from last pointer (more compatible with modern sites)
            val now = SystemClock.uptimeMillis()
            if (!scrolling) {
                if (gestureDownTime == 0L) gestureDownTime = now
                val down = MotionEvent.obtain(
                    gestureDownTime, now, MotionEvent.ACTION_DOWN, lastInjectX, lastInjectY, 0
                )
                w.dispatchTouchEvent(down)
                down.recycle()
                scrolling = true
            }
            lastInjectX = min(WIDTH - 1f, max(0f, lastInjectX + dx))
            lastInjectY = min(HEIGHT - 1f, max(0f, lastInjectY + dy))
            val move = MotionEvent.obtain(
                gestureDownTime, SystemClock.uptimeMillis(),
                MotionEvent.ACTION_MOVE, lastInjectX, lastInjectY, 0
            )
            w.dispatchTouchEvent(move)
            move.recycle()
            // Also nudge with scrollBy for nested scrollers
            try {
                w.scrollBy(dx.toInt(), dy.toInt())
            } catch (_: Exception) {
            }
        }
    }

    fun injectKey(keyCode: Int, down: Boolean) {
        val w = webView ?: return
        mainHandler.post {
            val action = if (down) android.view.KeyEvent.ACTION_DOWN else android.view.KeyEvent.ACTION_UP
            val ev = android.view.KeyEvent(action, keyCode)
            w.dispatchKeyEvent(ev)
        }
    }

    fun injectText(text: String) {
        val w = webView ?: return
        mainHandler.post {
            val payload = org.json.JSONObject.quote(text)
            w.evaluateJavascript(
                """
                (function(t){
                  var el = document.activeElement;
                  if(!el) return;
                  if(t === '\b' || t === '\u0008'){
                    if(el.isContentEditable){
                      document.execCommand('delete'); return;
                    }
                    if('value' in el){
                      var s = el.selectionStart||el.value.length, e = el.selectionEnd||s;
                      if(s===e && s>0){ el.value = el.value.slice(0,s-1)+el.value.slice(e); try{el.selectionStart=el.selectionEnd=s-1;}catch(err){} }
                      else { el.value = el.value.slice(0,s)+el.value.slice(e); try{el.selectionStart=el.selectionEnd=s;}catch(err){} }
                      el.dispatchEvent(new Event('input',{bubbles:true}));
                    }
                    return;
                  }
                  if(el.isContentEditable){ document.execCommand('insertText', false, t); return; }
                  if('value' in el){
                    var s = el.selectionStart||el.value.length, e = el.selectionEnd||s;
                    el.value = el.value.slice(0,s) + t + el.value.slice(e);
                    try{ el.selectionStart = el.selectionEnd = s + t.length; }catch(err){}
                    el.dispatchEvent(new Event('input',{bubbles:true}));
                  }
                })($payload);
                """.trimIndent(),
                null
            )
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(w: WebView) {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true)
        val s = w.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.builtInZoomControls = false
        s.displayZoomControls = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        s.userAgentString =
            "Mozilla/5.0 (Linux; Android 12; POCO X3 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        w.setBackgroundColor(Color.WHITE)
        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                onState("url", url ?: "")
            }
        }
        w.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onState("progress", newProgress.toString())
            }
        }
    }

    private fun onImageAvailable(reader: ImageReader) {
        var image: Image? = null
        try {
            image = reader.acquireLatestImage() ?: return
            val now = SystemClock.elapsedRealtime()
            if (now - lastFrameSentAt < MIN_FRAME_INTERVAL_MS) {
                return
            }
            lastFrameSentAt = now

            val plane = image.planes[0]
            val buf: ByteBuffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * WIDTH

            // Copy into reusable bitmap (handle row padding)
            if (rowPadding == 0 && pixelStride == 4) {
                reusableBitmap.copyPixelsFromBuffer(buf)
            } else {
                val tmp = Bitmap.createBitmap(
                    WIDTH + rowPadding / pixelStride,
                    HEIGHT,
                    Bitmap.Config.ARGB_8888
                )
                tmp.copyPixelsFromBuffer(buf)
                val c = Canvas(reusableBitmap)
                c.drawBitmap(tmp, 0f, 0f, null)
                tmp.recycle()
            }

            jpegBuf.reset()
            reusableBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, jpegBuf)
            val b64 = Base64.encodeToString(jpegBuf.toByteArray(), Base64.NO_WRAP)
            onFrameJpegBase64(b64)
        } catch (e: Exception) {
            Log.w(TAG, "frame encode failed", e)
        } finally {
            try {
                image?.close()
            } catch (_: Exception) {
            }
        }
    }

    /** Presentation hosts the real WebView on the VirtualDisplay. */
    private class BrowserPresentation(
        context: Context,
        display: android.view.Display
    ) : Presentation(context, display) {
        lateinit var webView: WebView
            private set

        @SuppressLint("SetJavaScriptEnabled")
        override fun onCreate(savedInstanceState: android.os.Bundle?) {
            super.onCreate(savedInstanceState)
            webView = WebView(context)
            webView.layoutParams = WindowManager.LayoutParams(WIDTH, HEIGHT)
            setContentView(webView)
        }
    }
}
