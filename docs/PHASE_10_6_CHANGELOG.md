# Phase 10.6 changelog

## Interaction
- UV drag uses low-pass filter on deltas (jitter down, lag limited)
- Fixed panelGesture.dragAcc (was incorrectly incrementing a boolean property)
- Scroll classification threshold slightly raised for cleaner click vs scroll

## Performance
- Browser JPEG paint skipped when web panel hidden
- Adaptive paint interval from perf mode + live FPS
- CSS3D `object.visible` synced to `element.hidden`
- Extra hand-track skip when no hand and frame time high
- Quality mode DPR cap 1.75; native JPEG intervals slightly leaner

## Phase 11 prep (no UI)
- `userData.resize` / `userData.surface` on panels (`flat`, curvature 0)
