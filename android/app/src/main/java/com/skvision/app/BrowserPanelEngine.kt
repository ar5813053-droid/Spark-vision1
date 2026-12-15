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

    /**
     * Inject a touch event. Coordinates are in WebView CSS pixels (0..WIDTH, 0..HEIGHT).
     * action: 0 DOWN, 1 UP, 2 MOVE, 3 CANCEL (MotionEvent constants).
     */
    fun injectPointer(action: Int, x: Float, y: Float) {
        val w = webView ?: return
        val cx = min(WIDTH - 1f, max(0f, x))
        val cy = min(HEIGHT - 1f, max(0f, y))
        mainHandler.post {
            val t = SystemClock.uptimeMillis()
            val ev = MotionEvent.obtain(t, t, action, cx, cy, 0)
            try {
                w.dispatchTouchEvent(ev)
            } finally {
                ev.recycle()
            }
        }
    }

    fun injectScroll(dx: Float, dy: Float) {
        val w = webView ?: return
        mainHandler.post {
            // dy > 0 means finger moved down → content scrolls up (negative)
            w.flingScroll(dx.toInt(), (-dy).toInt())
            // Also dispatch a small drag for sites that ignore flingScroll
            val t = SystemClock.uptimeMillis()
            val x = WIDTH / 2f
            val y = HEIGHT / 2f
            val down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0)
            val move = MotionEvent.obtain(t, t + 16, MotionEvent.ACTION_MOVE, x, y + dy, 0)
            val up = MotionEvent.obtain(t, t + 32, MotionEvent.ACTION_UP, x, y + dy, 0)
            try {
                w.dispatchTouchEvent(down)
                w.dispatchTouchEvent(move)
                w.dispatchTouchEvent(up)
            } finally {
                down.recycle(); move.recycle(); up.recycle()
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
            // Best-effort: focus + javascript insert for editable fields
            w.evaluateJavascript(
                """
                (function(t){
                  var el = document.activeElement;
                  if(!el) return;
                  if(el.isContentEditable){ el.textContent += t; return; }
                  if('value' in el){
                    var s = el.selectionStart||el.value.length, e = el.selectionEnd||s;
                    el.value = el.value.slice(0,s) + t + el.value.slice(e);
                    try{ el.selectionStart = el.selectionEnd = s + t.length; }catch(e){}
                    el.dispatchEvent(new Event('input',{bubbles:true}));
                  }
                })(${org.json.JSONObject.quote(text)});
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
