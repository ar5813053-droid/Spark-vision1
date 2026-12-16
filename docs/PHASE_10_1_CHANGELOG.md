# Phase 10.1 changelog

## Voice
- User session stays active until 3s silence after last speech activity (partial/final/RMS).
- Accumulate best transcript across Android recognition segments.
- Auto-restart SpeechRecognizer while session active.
- Max session 45s; cancel stops and releases resources.
- EXTRA silence lengths raised for longer utterances.
- Execute only after final silence-based result.

## Hands
- Remove `currentTime` equality gate; rate-limit by wall clock.
- Monotonic MediaPipe timestamps.
- Track in rAF before gestures + after render (busy lock).
- Canvas downscale with video fallback.
- Safer `toScr` when video size unknown.
- Slightly lower detection thresholds; skeleton always drawn when enabled.
