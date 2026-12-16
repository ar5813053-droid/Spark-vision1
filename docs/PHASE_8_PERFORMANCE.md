# Phase 8 — Performance optimization

## Profiles (Settings menu)

| Mode | DPR cap | Hand detect | Browser encode |
|------|---------|-------------|----------------|
| Quality | min(device, 2) | every frame | ~30 fps, JPEG 70 |
| Balanced (default) | min(device, 1.5) | every 2nd | ~20 fps, JPEG 55 |
| Performance | 1.0 | every 3rd | ~12 fps, JPEG 40 |

Auto-downshift when measured rAF FPS < 22 for a 1s window, or thermal ≥ severe.

## Client measurements (HUD)

Toggle **Perf HUD** in settings. Shows measured rAF FPS, smoothed frame time, handHz, browserHz, decode drops, optional `performance.memory`, native frame stats, thermal status.

## Native

- Adaptive `minFrameIntervalMs` / `jpegQuality` via `setPerfMode`
- ImageReader still drops intermediate frames (acquireLatest only)

## Not claimed

Smoothness on Poco X3 Pro without device logs. CI cannot measure Adreno 640 FPS.
