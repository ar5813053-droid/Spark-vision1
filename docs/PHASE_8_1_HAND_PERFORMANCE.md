# Phase 8.1 — Hand tracking performance

## Device observation (user, Poco X3 Pro)

| Scenario | Reported FPS |
|----------|----------------|
| No hand in frame | ~40–50 |
| Hand detected | ~28–30 |

Interpretation: MediaPipe `detectForVideo` on full camera frames is the main incremental cost when a hand is present (and when searching continuously).

## Code changes

1. **Low-res inference canvas** — MediaPipe runs on 480×360 / 320×240 / 256×192 (by profile). Passthrough preview is unchanged.
2. **Post-render scheduling** — `handle()` uses previous landmarks; `scheduleTrack()` runs after WebGL/CSS3D so inference does not delay the current frame submission.
3. **Adaptive rate** — search (no hand) every N+1 frames; still hand every N; moving/pinching every 1.
4. **Same-frame drop** — skip if `cam.currentTime` unchanged.
5. **HUD** — `infer ms`, `prep ms`, `totalHand ms`, inference size, delegate, adaptive every.

## Accuracy

Landmarks remain normalized 0–1; pinch thresholds and pointer mapping unchanged.

## Measurements not available here

CI cannot re-measure Poco X3 Pro. After install, enable **Perf HUD** and compare scenarios A–F.
