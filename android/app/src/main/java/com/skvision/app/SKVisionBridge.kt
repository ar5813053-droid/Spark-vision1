package com.skvision.app

import android.webkit.JavascriptInterface

/**
 * JS ↔ Android bridge exposed as window.SKVisionNative.
 */
class SKVisionBridge(private val host: MainActivity) {

    @JavascriptInterface
    fun isNative(): Boolean = true

    @JavascriptInterface
    fun engineName(): String = "Android WebView VirtualDisplay panel engine"

    @JavascriptInterface
    fun supportsPanelTexture(): Boolean = true

    @JavascriptInterface
    fun openBrowser(url: String?) {
        host.runOnUiThread { host.openPanelBrowser(url ?: "https://www.google.com/") }
    }

    @JavascriptInterface
    fun openBrowserSlot(slot: String?, url: String?) {
        host.runOnUiThread {
            host.openPanelBrowserSlot(slot ?: "monC", url ?: "https://www.google.com/")
        }
    }

    @JavascriptInterface
    fun setActiveBrowserSlot(slot: String?) {
        host.runOnUiThread { host.setActiveBrowserSlot(slot ?: "monC") }
    }

    @JavascriptInterface
    fun latestFrameSlot(slot: String?): String =
        host.latestPanelFrameB64(slot ?: "monC")


    @JavascriptInterface
    fun browserNavigate(url: String?) {
        host.runOnUiThread { host.panelNavigate(url ?: "https://www.google.com/") }
    }

    @JavascriptInterface
    fun browserBack() {
        host.runOnUiThread { host.panelBack() }
    }

    @JavascriptInterface
    fun browserForward() {
        host.runOnUiThread { host.panelForward() }
    }

    @JavascriptInterface
    fun browserReload() {
        host.runOnUiThread { host.panelReload() }
    }

    @JavascriptInterface
    fun browserHome() {
        host.runOnUiThread { host.panelNavigate("https://www.google.com/") }
    }

    @JavascriptInterface
    fun browserClose() {
        host.runOnUiThread { host.closePanelBrowser() }
    }

    @JavascriptInterface
    fun closeBrowserSlot(slot: String?) {
        host.runOnUiThread { host.closePanelBrowserSlot(slot ?: "monC") }
    }

    @JavascriptInterface
    fun browserNewTab(url: String?) {
        host.runOnUiThread { host.panelNavigate(url ?: "https://www.google.com/") }
    }

    @JavascriptInterface
    fun openExternalChrome(url: String?) {
        host.runOnUiThread { host.openInChrome(url) }
    }

    @JavascriptInterface
    fun currentUrl(): String = host.panelCurrentUrl()

    @JavascriptInterface
    fun panelWidth(): Int = BrowserPanelEngine.WIDTH

    @JavascriptInterface
    fun panelHeight(): Int = BrowserPanelEngine.HEIGHT

    @JavascriptInterface
    fun pointer(action: String?, nx: Float, ny: Float) {
        host.panelPointer(action ?: "up", nx, ny)
    }

    @JavascriptInterface
    fun pointer2(action: String?, nx: Float, ny: Float) {
        host.panelPointer2(action ?: "up", nx, ny)
    }

    @JavascriptInterface
    fun scroll(dx: Float, dy: Float) {
        host.panelScroll(dx, dy)
    }

    @JavascriptInterface
    fun endScroll() {
        host.panelEndScroll()
    }

    @JavascriptInterface
    fun typeText(text: String?) {
        if (text != null) host.panelTypeText(text)
    }

    @JavascriptInterface
    fun latestFrame(): String = host.latestPanelFrameB64()

    @JavascriptInterface
    fun setPerfMode(mode: Int) {
        host.runOnUiThread { host.setPanelPerfMode(mode) }
    }

    @JavascriptInterface
    fun browserFrameStats(): String = host.panelFrameStats()

    @JavascriptInterface
    fun thermalStatus(): String = host.thermalStatus()

    @JavascriptInterface
    fun openFullscreenBrowser(url: String?) {
        host.runOnUiThread { host.showNativeBrowser(url ?: "https://www.google.com/") }
    }

    @JavascriptInterface
    fun sparkListen() {
        host.runOnUiThread { host.sparkListen() }
    }

    @JavascriptInterface
    fun sparkStop() {
        host.runOnUiThread { host.sparkStop() }
    }

    @JavascriptInterface
    fun sparkManualHtml(): String = host.sparkManualHtml()

    @JavascriptInterface
    fun sparkCommandCount(): Int = host.sparkCommandCount()

    @JavascriptInterface
    fun sparkSttAvailable(): Boolean = host.sparkSttAvailable()

    @JavascriptInterface
    fun setInputDiag(on: Boolean) {
        host.runOnUiThread { host.setInputDiag(on) }
    }

    @JavascriptInterface
    fun inputDiag(): String = host.inputDiagSnapshot()

    @JavascriptInterface
    fun openInputDiagPage() {
        host.runOnUiThread { host.openPanelBrowser("file:///android_asset/www/input-diag.html") }
    }

    @JavascriptInterface
    fun notificationAccessEnabled(): Boolean = host.notificationAccessEnabled()

    @JavascriptInterface
    fun openNotificationAccessSettings() {
        host.runOnUiThread { host.openNotificationAccessSettings() }
    }

    @JavascriptInterface
    fun dismissNotification(key: String?) {
        if (key.isNullOrBlank()) return
        host.runOnUiThread { host.dismissNotificationKey(key) }
    }

    @JavascriptInterface
    fun activeNotifications(): String = host.activeNotificationsJson()
}
