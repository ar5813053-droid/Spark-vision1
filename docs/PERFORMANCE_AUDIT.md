# Performance Audit — Spark Vision (Phase 8)

**Scope:** Static + dynamic code inspection of the repository as of Phase 6.  
**Not included:** Physical Poco X3 Pro FPS/latency numbers (no device attached to CI).

## Architecture cost centers (ranked by expected impact)

| Rank | Subsystem | Code evidence | Why it costs |
|------|-----------|---------------|--------------|
| 1 | Browser frame pipeline | `BrowserPanelEngine`: ImageReader → Bitmap copy → JPEG → Base64 → JS `Image` → canvas | Full-frame encode + large string transfer + decode every ~33 ms at 1280×720 |
| 2 | Main rAF loop | `loop()` always: MediaPipe handle, CSS3D `css.render`, WebGL `gl.render`, hands canvas, env, FX | Couples tracking + stereo CSS3D + WebGL every frame |
| 3 | MediaPipe Hands | Runs on camera frames; default path processes as fast as video delivers | CPU-heavy ML on Snapdragon 860 |
| 4 | High DPR canvases | `DPR = devicePixelRatio` applied to hands/env/fx + WebGL | On a 1080p phone DPR 2.75 → large canvas fill rate |
| 5 | CSS3D panel count | Every visible panel transformed + filtered (glass blur) | GPU fill + compositing |
| 6 | Camera 1280×720 ideal | `getUserMedia` ideal 1280×720 | Bandwidth into MediaPipe |
| 7 | `saveLayout` every 3s | `setInterval(saveLayout, 3000)` | Minor JSON/localStorage cost |
| 8 | Permanent lights | Hemisphere + directional always on | Small vs other items |

## Specific code findings

1. **JPEG@60 every 33ms** (`MIN_FRAME_INTERVAL_MS = 33`, `JPEG_QUALITY = 60`) — fixed cost independent of whether the page changed.
2. **No stale-frame drop on JS side** — every `skvision-frame` triggers `paintPanelFrame` which allocates a new data-URL decode path.
3. **WebGL antialias always on** — `antialias: true`.
4. **No performance profile** — no way to trade quality for FPS under load.
5. **Hand tracking not frame-gated** — processes every available video frame when `hl` is true.
6. **CSS3D + WebGL both full-rate** even when browser panel is the only interactive surface.
7. **VirtualDisplay cannot feed WebGL texture** while frontend is inside WebView (architectural limit; documented in Phase 4). Alternatives still require a copy path unless native compositor rewrite.

## What this phase optimizes (without architecture rewrite)

- Adaptive quality profiles (Quality / Balanced / Performance).
- Cap pixel ratio, reduce MediaPipe rate/complexity, throttle browser encode.
- Drop stale browser frames; reuse decode path where possible.
- Optional performance HUD with **measured** client FPS only (no fabricated CPU %).
- Thermal-aware downshift when `PowerManager` thermal status is available on Android.

## What still requires device measurement

- Actual FPS with Google open on Poco X3 Pro.
- End-to-end touch latency.
- Sustained session thermal behavior.
- Battery drain comparison.

