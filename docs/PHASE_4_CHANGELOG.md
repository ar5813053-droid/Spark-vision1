# Phase 4 Changelog — Live Chromium in VR Floating Panel

## Added
- `BrowserPanelEngine`: VirtualDisplay 1280×720 Presentation WebView, ImageReader frame capture, JPEG transfer, MotionEvent injection
- Bridge: `supportsPanelTexture`, `latestFrame`, `pointer`, `scroll`, `typeText`, panel navigation
- Frontend: `.wcanvas` live surface; iframe hidden when native panel mode active
- Hand pinch on browser panel → native pointer down/move/up
- Touch/pointer on canvas → native pointer + scroll
- Branch intent: `feature/vr-native-browser-texture`

## Preserved
- CSS3D panel chrome, distances, glass UI
- Hand tracking, passthrough, games, Spotify, stocks, PS5, YouTube embed player
- Phase 3 fullscreen browser as `openFullscreenBrowser` fallback
- Phase 2 iframe path when not in APK

## Not done until device prototype passes
- Multi-tab textured panels
- Full social QA matrix on device
- Measured FPS/latency on Poco X3 Pro (see performance report)
