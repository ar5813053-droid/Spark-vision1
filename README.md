# Spark Vision (SK Vision)

Mixed-reality smartphone VR experience: camera passthrough, hand tracking, floating glass panels, and a native Android Chromium browser path for full-site browsing inside the spatial UI.

## Repository layout

```
index.html                 # Web frontend (Three.js + CSS3D + MediaPipe)
android/                   # Native Android wrapper (Kotlin)
  app/src/main/...         # MainActivity, BrowserPanelEngine, bridge
  app/src/main/assets/www/ # Bundled copy of the frontend
docs/                      # Architecture, phase changelogs, limitations
.github/workflows/         # CI: build debug APK
```

## Features preserved

- Camera passthrough and device-orientation head tracking
- MediaPipe hand tracking (pinch, dwell, palm app ring)
- CSS3D floating panels (YouTube embed, Spotify, stocks, weather, keyboard, PS5 cast)
- Air draw, pop game, 3D objects, room/space worlds
- Phase 2 Google search + browser controls (iframe fallback)
- Phase 3–4 Android WebView engine and in-panel live browser pipeline

## Build the Android APK (local)

Requirements: Android Studio (Hedgehog+), JDK 17, SDK 34.

1. Open the `android/` folder in Android Studio.
2. Sync Gradle; install SDK Platform 34 if prompted.
3. Run on a physical device, or **Build > Build APK(s)**.

CLI:

```bash
cd android
./gradlew assembleDebug
# output: app/build/outputs/apk/debug/app-debug.apk
```

## GitHub Actions

Workflow `.github/workflows/android-build.yml` builds `assembleDebug` on Ubuntu and uploads artifact **Spark-Vision-debug.apk**.

Actions tab → latest successful run → Artifacts → download.

## Web-only mode

Host `index.html` over HTTPS and open in Chrome. Native panel browser requires the APK.

## Security note

Never commit personal access tokens or `local.properties` with machine-specific SDK paths.
