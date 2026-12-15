package com.skvision.app

import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * Strict client: never auto-proceed on SSL errors; keep navigation in-app for http(s).
 */
class SecureWebViewClient(
    private val onPage: (url: String?, title: String?) -> Unit,
    private val onError: (description: String?) -> Unit
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val url = request?.url?.toString() ?: return false
        val scheme = request.url?.scheme?.lowercase() ?: return false
        if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "data" || scheme == "blob") {
            return false // load inside WebView
        }
        // tel:, mailto:, intent: → let the activity handle via MainActivity override if needed
        return true
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        onPage(url, view?.title)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        onPage(url, view?.title)
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        if (request?.isForMainFrame == true) {
            onError(error?.description?.toString() ?: "Page failed to load")
        }
    }

    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
        // Never proceed automatically — cancel so the user is not put on an insecure page.
        handler?.cancel()
        onError("Secure connection failed (SSL). Open in Chrome if you trust the site.")
    }
}
