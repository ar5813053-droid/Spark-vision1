# Phase 12.4.16 — Triple-Live Browser Input Restoration

## Root cause
`startTripleLiveBrowsers()` set `_tripleLive = true` but left `panelTexOn = false`.
`pinchStart`, `sendBrowserPointer`, and `sendBrowserScroll` required `panelTexOn` only → no ACTION_DOWN.

## Fix
- `browserInputAvailable()` = native bridge && (`panelTexOn` || `_tripleLive`)
- pinchStart / sendBrowserPointer / sendBrowserScroll use the helper
- Does **not** call `setPanelTextureMode(true)` or unhide global `web`
- Monitor hits always `setActiveBrowserSlot` before UV dispatch
- `[INPUT-TRACE]` on down/up/reject (rate-limited)

## Preserved
Orientation controller, Fixed/MFSM authority, resize, launcher, notifications, triple-live engines.
