# Phase 12.4 root causes

## Blank windows on startup
Slot panels only showed “Pinch Focus…” text. Live WebView content appears only after focus. Fixed with logo + name + host preview cards (“Select to open”).

## Duplicated content after Focus
`slotFocus` copied the focused panel’s transform onto the shared `web` panel and hid the slot. Switching focus left the previous slot’s visual state wrong and `setPanelTextureMode(true)` called `front(web)`, which **snapped the browser to camera-forward**, collapsing positions.

## Unstable positions
`front(web)` on every texture-mode enable, plus transform copy between panels, plus no spatial window manager.

## Architecture decision
**Single live VirtualDisplay WebView** retained for Poco X3 Pro memory/GPU limits. Only the focused panel shows the live texture; others show independent preview identity. Multiple simultaneous WebViews not implemented (high RAM/GPU risk).

## Fixed mode
`SWM.root` follows head pose; panel local transforms stored by stable `panelId`. Toggle persists as `skv-fixed`.
