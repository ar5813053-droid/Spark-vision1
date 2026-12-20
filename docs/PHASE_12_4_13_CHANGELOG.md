# Phase 12.4.13 — Spatial Settings Popup & Floating Window Controls

## Changes

1. **Bottom HUD removed** — Menu, Camera (📸), Speaker (🔊) hidden from workspace. Actions remain via App Bar → More → Settings.

2. **More popup** — Apps + Settings categories with tab switch and horizontal swipe. Settings: Menu, Camera, Speaker, FPS On/Off, Status chip On/Off, Fixed mode, Recenter, Input diag.

3. **FPS meter** — `skv-fps-chip` localStorage (default On). Hides FPS from chip; status-only mode supported via `skv-status-chip`.

4. **Resize grip** — Diagonal cyan-striped BR corner, transparent, proportional sizing preserved.

5. **Window controls** — Circular glass Focus (◎) / Open (↗) / Close (×) in `.slotCtl`; transparent title bar.

## Preserved

Phase 12.4.12 Fixed transform authority (`SWM.locals` / `enforceVisibilityOnly` / `syncPanelAuthority`). Triple-live browsers, drag, keyboard, Spark AI.
