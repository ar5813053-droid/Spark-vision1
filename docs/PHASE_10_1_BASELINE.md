# Phase 10.1 baseline

Parent: `feature/phase-10-spark-ai-voice-agent` @ `0a8893e`

## Reported bugs (Poco X3 Pro)
1. STT stops mid-sentence / acts on incomplete speech.
2. Hand tracking produces no interaction.

## Root causes (code)

### Voice
`SpeechRecognitionManager` treated Android `onResults` as session end and invoked `onFinal` immediately. Android often ends recognition after a short pause, so long commands were truncated. There was no post-speech silence window and no session restart.

### Hand tracking
Combined issues:
- Gating on `cam.currentTime === lastT` can skip forever when WebView does not advance `currentTime` steadily for camera streams.
- Tracking deferred only via `requestIdleCallback` (easy to starve under load).
- MediaPipe VIDEO mode requires **strictly increasing** timestamps; wall-clock reuse could fail.
- `toScr` divided by zero-ish dimensions when `videoWidth` was 0.
