# Phase 12.4.7 — Three Live Websites, Transform Stability & Spark Vision Branding

## Transform root cause
1. `place()` could still run on workspace monitors (resizeP, front residual paths, layout helpers), rewriting world positions.
2. Fixed-mode `applyWorkspaceLocals` previously smashed quaternions with Euler (fixed in 12.4.6); residual writers still possible via `place()`.
3. Focus transitions did not hard-block placement.

### Corrections
- `place()` **refuses** monitors after `_workspaceBooted` and logs `[XFORM-BLOCK]` with stack.
- `front()` already no-ops monitors (12.4.6).
- Per-frame **pose drift check**: if a monitor moves >2 units without `_dragLock`, restore from MFSM.poses and log `[XFORM-DRIFT]`.
- MFSM remains pose authority.

## Multi-WebView architecture
- Up to **3** `BrowserPanelEngine` instances (`monC`, `monL`, `monR`), each with own VirtualDisplay, ImageReader, WebView, JPEG buffer.
- Bridge: `openBrowserSlot`, `setActiveBrowserSlot`, `latestFrameSlot`.
- JS: `startTripleLiveBrowsers()` on default workspace; paints each slot canvas from slot frames.
- Input focuses `setActiveBrowserSlot` without hiding other monitors when `_tripleLive`.
- GitHub remains on-demand via launcher (not a permanent 4th engine).

## UI / branding
- App Bar single-row, max-height 52px, grab hidden.
- Keyboard: `.` and emoji picker.
- App display name: **Spark Vision** (`strings.xml`, document title).
- Launcher icon: **not replaced** — exact user logo file was not present in the build workspace attachments; package still uses existing/system icon until asset is provided.

## Layout version
`12.4.7`
