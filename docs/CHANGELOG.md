# SK Vision — Android Compatibility Conversion Changelog

Date: 2026-12-15

## Summary

Minimal, targeted changes to run the existing SK Vision experience on Android Chrome while preserving the original UI, VR/passthrough architecture, hand tracking, features, and Three.js/CSS3D stack.

This is **not** a redesign. No features were removed. No visual redesign was applied.

## Files

| File | Action |
|------|--------|
| `index.html` | Updated for Android + cross-browser compatibility |
| `cast.html` | Not present in source package; PS5 cast still uses external Mac helper URL as in original |
| `CHANGELOG.md` | Added |
| `ANDROID_COMPATIBILITY_REPORT.md` | Added |
| `FEATURE_PRESERVATION_REPORT.md` | Added |
| `TESTING_REPORT.md` | Added |
| `LIMITATIONS.md` | Added |

## Code changes (by area)

### Meta / installability
- Kept `apple-mobile-web-app-capable`.
- Added `mobile-web-app-capable`, `theme-color`, `color-scheme`.
- Viewport: added `maximum-scale=1` (still `user-scalable=no`).

### CSS / input
- Font stack: added `Roboto` after system/Apple fonts (Android system default).
- `touch-action: none`, `user-select: none` on `html,body` to reduce Android Chrome gesture interference with hand UI.
- No color, radius, spacing, or panel layout changes.

### Camera (Android Chrome)
- New `openCamera()` with progressive constraint fallbacks:
  1. `facingMode: {ideal:'environment'}` + ideal resolution
  2. `facingMode: 'environment'` + ideal resolution
  3. `facingMode: 'environment'` only
  4. `video: true` last resort
- Explicit `playsinline` / `webkit-playsinline` + muted after stream attach.
- Clearer permission / NotFound / generic error messages (Chrome settings language, not Safari-only).

### Device orientation / motion
- Existing iOS `DeviceOrientationEvent.requestPermission` path retained.
- Android path: treat motion OK if `DeviceOrientationEvent` **or** `ondeviceorientation` exists.
- `orientationchange` → delayed `resize()` for WebGL/CSS3D after rotate.
- On `visibilitychange` resume: if camera stream exists and video is paused, call `play()` (Android often freezes camera when tabbed away).

### Copy / comments (non-visual)
- Start card: “Your phone…” and “Chrome (Android) or Safari” instead of iPhone/Safari-only.
- Comments that said “iPhone” adjusted to platform-neutral wording.
- Sound test toast: “silent/vibrate mode” wording.

### Snapshot share
- Web Share API file share unchanged when available.
- Fallback: `navigator.share` without files, then `<a download>` for Android download managers.
- Long-press save toast retained as final fallback.

### Unchanged by design
- Three.js + CSS3DRenderer architecture
- MediaPipe Hand Landmarker pipeline
- All panels (YouTube, browser, Spotify, stocks, keyboard, weather, clock, PS5 cast)
- Air draw, pop game, 3D objects, space/room worlds
- Palm app ring, pinch / dwell / fist gestures
- Layout save/restore (`localStorage`)
- PeerJS PS5 cast flow and external Mac cast page URL
- Glass UI, cyan accent `#5ee0ff`, panel geometry and distances
