# Android Compatibility Report — SK Vision

## Target

- Android smartphones
- Google Chrome (current stable)
- HTTPS origin (required for camera, sensors, and many media APIs)
- Browser-based only (no native APK)

## Platform APIs audited

| Area | Original | Android status after conversion |
|------|----------|----------------------------------|
| Camera (`getUserMedia`, rear) | `facingMode: {ideal:'environment'}` | Progressive fallbacks; rear preferred |
| Permission denial UX | Safari-oriented message | Chrome-oriented + NotAllowed / NotFound |
| Device orientation | iOS `requestPermission` + event | Same + Android auto-grant path + `ondeviceorientation` check |
| Screen orientation angle | `screen.orientation` / `window.orientation` | Unchanged (supported on Chrome) |
| Video autoplay / inline | `playsinline`, muted | Explicit attributes for Chrome/WebView |
| WebGL / Three.js | WebGLRenderer + CSS3DRenderer | Unchanged; Chrome has solid WebGL2/WebGL support |
| MediaPipe Hands | CDN `@mediapipe/tasks-vision` GPU→CPU | Same; works on Android Chrome when WASM/GPU available |
| Geolocation (weather) | `navigator.geolocation` | Unchanged; Chrome prompts normally |
| WebRTC / PeerJS (PS5 cast) | PeerJS + STUN | Unchanged; works on Chrome when network allows |
| Web Share / save snapshot | `canShare({files})` | File share → generic share → download link |
| AudioContext beep test | `AudioContext \|\| webkitAudioContext` | Unchanged |
| localStorage layout | Used | Unchanged |
| Touch / pointer events | pointer + click | Unchanged; `touch-action:none` reduces interference |
| Background / resume | `pagehide` / `visibilitychange` save | + camera `play()` on resume |

## iOS-specific items handled

- `apple-mobile-web-app-capable` kept for dual support.
- `DeviceOrientationEvent.requestPermission` only runs when present (iOS).
- Safari-only error copy replaced with dual Chrome/Safari guidance.
- Start instructions no longer claim “iPhone only”.

## HTTPS

Camera, device orientation (in practice), and secure contexts are required. Host on HTTPS. `localhost` is acceptable for local Chrome debugging.

## Sensors in VR Box

Gyroscope / accelerometer via `deviceorientation` remain the head-tracking source. Place the phone in a VR box with the rear camera facing the room for passthrough, same as the original design intent.
