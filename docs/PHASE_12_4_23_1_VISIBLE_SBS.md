# Phase 12.4.23.1 — Visible dual-lens SBS

## Device symptom
Completely black screen; only MediaPipe hand skeletons visible.

## Root cause
1. `#cam` forced to `opacity:0` while passthrough depended on canvas blit that was overwritten/covered.
2. Full-screen black `#vrEyeMask` + opaque layers hid camera and panels.
3. Hand canvas (z higher relative to holes) still showed landmarks → proved camera frames exist for MediaPipe.

## Fix
- `#cam` stays **visible** full-bleed under everything (`object-fit:cover`).
- SVG mask only blacks **outside** two large rounded lens holes.
- Transparent WebGL; CSS3D mirrored both eyes through the holes.
- Resize + `cam.play()` after orientation settles.
