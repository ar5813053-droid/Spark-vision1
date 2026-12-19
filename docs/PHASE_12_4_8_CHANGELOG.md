# Phase 12.4.8 — Spatial Stability, Precision Hand Interaction & Final Branding

## Windows behind user
**Root cause:** Head-follow (`SWM.fixed` / `updateWorkspaceRoot` + `applyWorkspaceLocals`) could keep applying camera-relative poses so the workspace appeared to swing behind the user. Combined with aggressive pose capture during focus, world anchors were unstable.

**Fix:**
- Force **world-anchored** mode after workspace boot (`SWM.fixed = false`, root identity).
- Saved layouts no longer auto-enable Fixed.
- Drift restore only in world mode (threshold 5 units); skip when Fixed ON.
- `place()` still blocked on monitors after boot (12.4.7).

## Click accuracy
**Root cause:** `panelNormFromXY` always used the global `web` panel plane, not the monitor under the ray — so UV mapped to the wrong surface when three live sites were visible.

**Fix:**
- `panelUnderCursor` ray-hits Claude/ChatGPT/Grok/GitHub/web.
- UV from that panel’s content (`slotLive` canvas / wbox).
- `setActiveBrowserSlot` routes MotionEvents to the matching WebView.

## App Bar drag
- Grab bar visible again on App Bar.
- Chrome detection treats App Bar non-icon area as draggable.
- Pose locked after default placement.

## Resize
- Larger 56px BR grip, higher z-index.
- Pinch prioritizes `.rz-br` before content click.
- On release: unlock, MFSM capture, saveLayout.

## Branding
- Exact user logo `1000136259.png` → mipmap adaptive/legacy icons.
- Manifest `@mipmap/ic_launcher`.
- App name remains Spark Vision.

## Layout version
`12.4.8`
