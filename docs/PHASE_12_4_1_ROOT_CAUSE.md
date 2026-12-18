# Phase 12.4.1 — transform stability root causes

## Video symptoms
- Launch: panels present but orientation/layout unstable
- Open one window → all windows jump behind the user
- Opened window appears ~90° rotated / curvature changes
- Manual fixes do not stick

## Root causes (code-confirmed)

1. **Fixed (head-follow) applied with identity camera**  
   If `skv-fixed=1` was saved, startup attached `WorkspaceRoot` to `camera.quaternion` before `deviceorientation` provided real pose (identity). `captureWorkspaceLocals` then stored wrong relative transforms. When orientation arrived, `applyWorkspaceLocals` projected the whole workspace **behind / around** the user.

2. **`openWeb` → `setPanelTextureMode(true)` historically called `front(web)`**  
   `front()` uses `place(fwd(), dist)` + `lookAt(0,0,0)`, snapping the live browser to current view center and fighting slot poses. (Partially fixed in 12.4; still needed strict `bringFront: false` on focus path.)

3. **No transform locks across panels**  
   Focusing one slot did not snapshot/restore sibling transforms, so any accidental place/front/Fixed update could move the whole set.

4. **Workspace restore before orientation ready**  
   `restoreLayout` / `applyDefaultWorkspace` ran immediately at boot while head pose was still default.

## Fixes
- Always boot **Fixed OFF**; user enables Fixed only after tracking ready
- `orientationReady()` gate for Fixed updates and deferred workspace boot (≤4s wait)
- `lockPanelXform` / `restoreLockedXform` around focus
- Focus path does not call `front()`; openBrowser with `bringFront: false`
- `place()` re-applies intentional `userData.rot` after lookAt
- Transform diagnostic logs: `[XFORM] reason id pos quat`
