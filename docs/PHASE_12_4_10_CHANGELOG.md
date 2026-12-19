# Phase 12.4.10 — Duplicate Window Lifecycle, Orientation Recovery & Natural Pinch-Resize

## 1. Duplicate windows on App Bar launch
**Root cause:** `setPanelTextureMode(true)` always called `showPanelVisual(web)`, so focusing a monitor slot also unhid the global `web` panel. Result: blank slot (Focus/Close) + separate live `web` window. Closing the slot left `web` blank/orphaned.

**Fix:**
- When `_tripleLive`, `setPanelTextureMode` keeps `web` **hidden**.
- `launchAppItem` matches hostname to Claude/ChatGPT/Grok/GitHub and focuses that slot only.
- Non-slot apps use `openWebInSingleWindow()` (single `web` panel).
- Triple-live start forces `web.element.hidden = true`.

## 2. Rotated window recovery
**Root cause:** `dragTo` updates position only (correct for drag stability) but never corrected orientation when the user brought a panel in front.

**Fix:** On `endDrag`, if the panel faces away from the camera (`dot < 0.35`) or has significant roll/pitch, call `uprightFaceToward(camera)` once for that panel only, clear local rot offsets, then save pose.

## 3. Pinch-resize
- Grip size proportional to panel width (`7%`, clamped 28–48px).
- Max size raised to 1600×1200.
- Continuous BR drag with scale 1.6 and aspect-preserving growth.
- Position frozen during resize.

## Layout version
`12.4.10`
