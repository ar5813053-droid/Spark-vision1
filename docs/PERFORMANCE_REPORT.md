# Performance Report — Phase 4

## Target device (user-specified)

Poco X3 Pro — Snapdragon 860, 8 GB RAM, Android 12  
Browser capture resolution: **1280×720**, throttle **~15 FPS**, JPEG quality **55**.

## Measurements in this environment

**None.** No Android SDK emulator/device was available to install the APK or sample:

- VR rendering FPS
- Browser frame delivery FPS
- End-to-end interaction latency
- GPU / CPU / RAM
- Frame drops
- Camera / hand-tracking stability under load

Do not treat any numbers as real device results.

## Expected characteristics (engineering guidance only — not test data)

- JPEG path adds encode + bridge + decode cost; interaction latency often tens to low hundreds of ms.
- 15 FPS panel update is a prototype default to protect VR/hand tracking headroom on mid-range SoCs.
- Raising resolution or FPS increases RAM bandwidth and may starve MediaPipe / Three.js.

## Required on-device protocol

1. Build debug APK; install on Poco X3 Pro.
2. Open panel browser → Google.
3. adb shell dumpsys gfxinfo / simple on-screen FPS overlay for VR layer.
4. Log timestamps: pointer down in JS → onPage action (use chrome remote debugging on the Presentation WebView if visible to tools).
5. Record RSS via `adb shell dumpsys meminfo com.skvision.app`.
