# Phase 12.4.12 — Fixed Mode Transform Conflict Fix

## Root cause (from 12.4.11)

With Fixed ON, every frame ran:

`updateWorkspaceRoot` → `applyWorkspaceLocals` (root-relative) → **`MFSM.enforce()`** (absolute world `MFSM.poses`).

Focus sets `MFSM.active`, which armed the enforce path. Stale world poses overwrote all monitors → global jump that stuck.

## Fix

1. **`applyWorkspaceLocals`**: never call `MFSM.enforce()`; call **`enforceVisibilityOnly()`** (no position/quaternion writes).
2. **`MFSM.enforce()`**: if `SWM.fixed`, delegate to visibility-only and return.
3. **`syncPanelAuthority(o)`**: after drag/resize, update `SWM.locals` when Fixed ON and refresh that panel’s `MFSM.poses`.
4. **Focus**: `enforceVisibilityOnly` only; no pose writes.
5. **Diagnostics**: rate-limited `[XFORM-WRITE]` logs (fn, panelId, fixed, active, space, from→to).

## Authority

| Mode | Transform authority |
|------|---------------------|
| Fixed ON | `SWM.locals` |
| Fixed OFF | World poses / `MFSM.poses` for monitors when enforce is used |

## Not changed

Triple-live WebViews, click/scroll, App Bar, keyboard, Spark AI, save/restore, orientation recovery.
