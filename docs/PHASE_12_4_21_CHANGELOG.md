# Phase 12.4.21 — Landscape VR Box Fix

## Root cause
`screen.orientation.lock('landscape')` is unreliable inside Android WebView.
Activity used `android:screenOrientation="fullUser"`, so the device stayed portrait and SBS used narrow width.

## Fix
- Native `SKVisionNative.setVrMode(true/false)` → `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` / `FULL_USER`
- Immersive sticky fullscreen while VR is on
- Deferred `resize()` after orientation + `vr-orientation` events from native
- Stereo viewports remain horizontal left/right halves
