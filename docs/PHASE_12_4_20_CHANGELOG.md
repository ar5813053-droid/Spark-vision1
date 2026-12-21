# Phase 12.4.20 — Dual-Lens VR Box Support

## Architecture
- `THREE.StereoCamera` for WebGL left/right eye projections (shared `glScene`)
- Single CSS3D pass (cyclopean) — no duplicated DOM/WebViews
- Shared camera pose, hand tracking, AI, music, workspaces

## Features
- Normal / VR Box mode toggle (persistent)
- IPD (mm), distortion vignette strength, scale, align X/Y, depth scale
- Calibration grid, reset
- SBS pointer remap for pinch/raycasts
- Landscape fullscreen attempt when enabling VR

## Honest limits
- Single rear camera = monocular passthrough mirrored to both eyes
- CSS3D panels are not full per-eye parallax (WebGL meshes are)
