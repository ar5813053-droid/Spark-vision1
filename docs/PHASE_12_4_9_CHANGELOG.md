# Phase 12.4.9 — Critical Workspace Transform & Input Pipeline Repair

## Root causes (Phase 12.4.8 regressions)

### 1. Cannot move windows
`dragTo()` called `place()`. After 12.4.7/8, `place()` **refused all monitor moves** after boot. Drag therefore never updated Claude/ChatGPT/Grok/GitHub positions.

### 2. Windows jump behind user on Focus/Close
`slotFocus` called `MFSM.captureAll()` + `MFSM.enforce()` + delayed re-enforce, and opened browsers in ways that raced with pose authority. Combined with every-frame **XFORM-DRIFT auto-snap**, any transient pose error became permanent/wrong relative layout.

### 3. Website clicks fail
`panelNormFromXY` fell back to global `web` when ray miss; website interact required `panelTexOn` (single-web path), so triple-live slots never completed pointer up/down reliably.

### 4. Close does nothing useful / buttons move workspace
Close ran full MFSM enforce instead of hide-only. Button hits could fall through into drag/interact paths.

## Fixes
| Issue | Fix |
|-------|-----|
| Drag | `startDrag` sets `_dragLock`; `dragTo` sets position directly (no blocked `place`); `endDrag` updates MFSM pose for that panel only |
| place() | Allows monitors when `_dragLock` or active `drag.o` |
| Drift | **Log only** — no per-frame snap |
| Focus | Slot/input switch only — **no** capture/enforce/move |
| Close | Hide this panel only — **no** sibling pose changes |
| UV | No fallback to `web`; null if no valid browser hit |
| Interact | Works with `_tripleLive` without `panelTexOn` |
| Buttons | Dedicated `gestureMode='button'` priority path |

## Layout version
`12.4.9`
