# Phase 12.4.5 — Workspace Stability & Minimal Spatial UI

## Root causes
1. **Disappearing monitors on focus** — Focus hid the active slot but did not forcibly re-show siblings; combined with `openWeb`/`front` side effects, non-focused slots could stay hidden. Fixed by explicit sibling `showPanelVisual` after every focus and stale `focusGen` guard.
2. **Row alignment** — `front(web)` during browser pointer-down re-placed the web panel toward the camera and could disturb layout perception; focus path could leave poses unrestored after open. Removed `front(web)` from pointer path; focus restores locked transforms and asserts workspace invariant.

## UI
- Removed browser shortcuts (Open in Chrome, Touch, Rotate, YouTube, Google, HN, Example, …)
- Minimal bar: Back / Forward / Reload / Home / Close
- Larger main monitors (default ~680×460)
- Compact App Bar / Keyboard / Spark AI
- App Bar **More** popup (grid above bar)
- Bottom-right drag resize; removed +/- and edge strips

## Layout version
`12.4.5` — new default sizes applied on migration; user positions preserved when schema matches after save.
