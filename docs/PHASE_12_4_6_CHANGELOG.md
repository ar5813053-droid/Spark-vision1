# Phase 12.4.6 — Persistent Multi-Window Workspace & Transparent Minimal UI

## Root causes

### Disappearing monitors
Focus hid the active slot under the live `web` surface but sibling visibility was not owned by a single state machine. Async native browser open and Fixed-mode `applyWorkspaceLocals` could leave unrelated slots hidden or out of sync.  
**Fix:** `MFSM` (Monitor Focus State Machine) owns poses + visibility. `enforce()` after every focus/close and on delayed timers; asserts non-active monitors are not hidden unless `_userHidden`.

### Position jumps / row alignment
1. `applyWorkspaceLocals` wrote **absolute Euler** (`rotation.set`) over quaternion upright facing.
2. `front()` could still re-place panels (including monitors) toward the camera.
3. `syncLiveWebToActiveSlot` required the slot DOM to be visible, so it failed while the slot was focus-hidden and other code paths compensated inconsistently.

**Fix:** capture/apply locals with **quaternion**; `front()` no-ops for the four monitors; sync uses `MFSM.poses`; focus only moves `web` to the frozen active pose.

## UI
- Larger professional BR resize grip (44px, diagonal bars)
- App Bar content-compact single row, reduced glass padding
- Selective transparency on utility wrappers (not content controls)

## Layout version
`12.4.6`
