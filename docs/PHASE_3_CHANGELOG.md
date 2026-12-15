# Phase 3 Changelog — Full Android VR Browser Engine

## Added

### Android application (`android/`)
- Kotlin/AndroidX project, `minSdk 26`, `targetSdk 34`, `applicationId com.skvision.app`
- `MainActivity`: hosts SK Vision in `vrWebView`; native browser in `browserLayer`
- `SKVisionBridge` (`window.SKVisionNative`): openBrowser, navigate, back/forward/reload/home, new tab, close, openExternalChrome
- `SecureWebViewClient`: in-app http(s) navigation; SSL errors cancelled
- Multi-tab WebViews with picker (new / switch / close)
- Cookie + DOM storage enabled on browser WebViews
- Chrome-like mobile user agent to reduce WebView blocks
- Permission dialogs for site camera/mic/location
- Progress bar, URL/search bar (Google default search), Open in Chrome, Back to VR
- Bundled `assets/www/index.html`

### Web frontend
- `nativeBridge()` / `hasNativeBrowser()` detection
- `openWeb()` routes to native WebView when bridge exists; iframe fallback otherwise
- Browser toolbar actions call native back/forward/reload/home/close when available
- `openWebExternal` prefers `openExternalChrome` in the APK
- `skvision-native` custom events when browser layer shows/hides
- Start card notes Android app for full-site browsing
- iframe tip text updated for native WebView path

## Preserved
- All Phase 1 Android compatibility paths
- Phase 2 Google search resolver, YouTube embed player, iframe fallback
- Hand tracking, passthrough, CSS3D panels, games, Spotify, stocks, PS5 cast, layouts, glass UI

## Not claimed
- Pixel-identical to full Chrome (extensions, isolated process model, etc.)
- In-panel WebGL texture of WebView (documented as future option)
- Bypass of DRM, ads, or site bot detection
