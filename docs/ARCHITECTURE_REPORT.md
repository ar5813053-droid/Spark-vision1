# Architecture Report — Phase 4 (Live WebView Inside VR Panel)

## Investigation conclusion

| Question | Answer |
|----------|--------|
| Can WebView render to a VirtualDisplay? | **Yes** — `DisplayManager.createVirtualDisplay` + `Presentation` hosting a WebView. |
| Does WebView expose SurfaceTexture? | **No** public API for “WebView → SurfaceTexture”. |
| Can that SurfaceTexture bind into Three.js WebGL inside another WebView? | **No.** Chromium’s WebGL cannot import Android OES external textures from the app process. |
| Direct GPU texture share into the existing frontend? | **Not without rewriting SK Vision as a native OpenGL/Vulkan compositor.** |
| Lowest-latency approach that preserves Three.js-in-WebView? | VirtualDisplay → ImageReader frames → JPEG → JS canvas on the CSS3D browser panel, plus MotionEvent injection. |

## Chosen pipeline (prototype)

```
Android WebView (Presentation on VirtualDisplay 1280×720)
        ↓
ImageReader (RGBA)  ~15 FPS throttle
        ↓
JPEG encode (quality ~55)
        ↓
SKVisionNative.latestFrame()  (JS pulls on skvision-frame tick)
        ↓
<canvas class="wcanvas"> inside existing .panel CSS3D browser panel
        ↓
User sees live page world-locked in VR

Input:
  Hand pinch / touch on panel UV [0,1]²
        → SKVisionNative.pointer(down|move|up, nx, ny)
        → MotionEvent.dispatchTouchEvent(WebView)
  Scroll drag → injectScroll / drag gestures
  Keyboard (existing SK Vision keyboard) → typeText() → JS insert into active element
```

## What was rejected

1. **Fullscreen-only WebView (Phase 3 alone)** — does not meet “inside floating panel”.
2. **iframe** — blocked by XFO/CSP on Google/YouTube/social.
3. **Screenshots only** — not interactive.
4. **MediaCodec/WebRTC encode loop** — extra latency vs ImageReader still ends as video/canvas.
5. **Native GL compositor rewrite** — would abandon the existing Three.js architecture (forbidden by preservation rules).

## Files

- `BrowserPanelEngine.kt` — VirtualDisplay + Presentation + ImageReader + input
- `SKVisionBridge.kt` — openBrowser, pointer, scroll, typeText, latestFrame, …
- `MainActivity.kt` — owns engine lifecycle
- `index.html` — canvas in browser panel, frame paint, UV input, hand pinch mapping

## Prototype scope

Single live panel, Google as default start URL, back/forward/reload/home, external Chrome fallback. Multi-tab texture surfaces deferred until prototype is device-validated.
