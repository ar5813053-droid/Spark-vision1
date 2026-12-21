# Phase 12.4.18.1 — Pinch Interaction Routing Fix

## Root cause
`pinchStart` armed window-drag `pend` for **any** `panelAt` hit. `handle()` promoted pend to drag after 14px **or** 180ms hold — so content pinches moved the whole window.

## Fix
- `isPanelChrome`: only title `.wbar`/`.grab` without controls (not top-18% heuristic)
- `isContentTarget`: lists/buttons/inputs/canvases
- Window drag pend only when chrome; content sets `gestureMode='content'` and clears pend
- Promote to drag only if `pend.chrome` and movement > 18px (no time-only drag)
- `pinchEnd` does not call `endDrag` unless a drag was active

## Preserved
Browser UV interact, resize handle, button acts, MFSM/SWM, music background, workspaces
