# Phase 10.2 baseline

Parent: Phase 10.1 @ `a42685c`

## Device-reported issues
| Issue | Observation |
|-------|-------------|
| Voice | Transcript appears; mic restarts; **no command executes** |
| FPS | Idle ~40–45; hands+windows ~15–20 |

## Voice root cause (code)
1. `onRmsChanged` treated ambient RMS > 2 as speech and **continuously reset** `lastSpeechAt`, so the 3s silence timer rarely fired.
2. `onResults` always **scheduleRestart**, so the session never stopped to finalize → `onFinal` / `CommandParser` never ran.
3. User symptom: continuous listening, no action.

## FPS cost centers (code, not device-profiled)
- MediaPipe `detectForVideo` on main rAF path (Phase 10.1 called track **twice** per frame).
- CSS3D panels + browser JPEG pipeline + camera.
