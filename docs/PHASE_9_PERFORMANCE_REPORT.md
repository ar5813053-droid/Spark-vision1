# Phase 9 performance report

## CI
Debug APK builds via GitHub Actions (see workflow run for this branch).

## Physical device (Poco X3 Pro)
**Not measured in CI.** Use Perf HUD after install:

Targets (engineering goals, not guarantees):
- Normal usage → aim 60 FPS
- Heavy multitask → aim 40–45 FPS

Record avg FPS, frame ms, handHz, infer ms for scenarios in PHASE_9_TESTING_REPORT.md.

## Expected cost reduction (qualitative)
- Less fill-rate from transparent panels (no glass overdraw)
- No balloon/FX/draw GPU work
- No antialias MSAA cost
- Hand path still low-res adaptive from 8.1
