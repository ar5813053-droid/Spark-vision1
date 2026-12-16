# Phase 6 — Native WebView touch

## Coordinate contract
- VirtualDisplay **1280×720 @ 160 DPI** → density **1.0**
- WebView layout pixels = CSS pixels = buffer pixels
- Panel UV (nx, ny) ∈ [0,1] → view (nx×1280, ny×720)

## Input path
1. Finger/hand on `.wcanvas` → normalized UV via `getBoundingClientRect`
2. `SKVisionNative.pointer(action, nx, ny)` → `BrowserPanelEngine.injectPointer`
3. Full `MotionEvent` with `TOOL_TYPE_FINGER` and shared `downTime`
4. On short tap without move: DOM `elementFromPoint` focus/click fallback (Google search box)
5. On drag release: velocity-based `flingScroll`
6. Second finger: `pointer2` for pinch-zoom
7. Keyboard: `typeText` into focused input

## Gesture separation
- Content canvas → webpage only
- Panel chrome / grab bar → window drag (Phase 5)
