# Phase 10.3.2 baseline — confirmed root causes

Parent: 10.3.1 @ `1c43a93`

## User report
Poco X3 Pro: YouTube/web pinches still dead; Spark AI buttons still dead after 10.3.1.

## Confirmed code causes

### 1. Duplicate touch dispatch (BrowserPanelEngine.dispatchFinger)
Events were sent independently to `decorView`, `root`, and `WebView`. The decorView already contains root→WebView, so the same gesture was delivered multiple times through one hierarchy — broken gesture sequences / cancelled clicks.

**Fix:** single path — `presentation.window.decorView.dispatchTouchEvent` only (WebView fallback only if Presentation missing).

### 2. Missing Spark AI `acts` handlers
`data-act="sparkAi|sparkManual|sparkHideBar|sparkShowBar"` had **no entries** in the `acts` object (lost after phase edits). `run()` called `acts[undefined]` → no-op. Toasts on other buttons did not apply.

**Fix:** restore full handlers (mic start/stop, manual, hide/show bar).

### 3. Input path opacity
No diagnostics proved whether UV→bridge→Presentation→WebView succeeded.

**Fix:** Input diag counters (JS + native), HUD line, diagnostic HTML page under assets.
