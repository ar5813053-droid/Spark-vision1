# Phase 10.3.1 baseline / root causes

Parent: Phase 10.3 @ `ff0475e`

## User reports
- Pinch on YouTube content does nothing.
- Spark AI bar buttons feel non-functional.

## Root causes (code inspection)

### Browser clicks
1. Touch injection used `WebView.dispatchTouchEvent` without `InputDevice.SOURCE_TOUCHSCREEN` and without delivering through the **Presentation** window hierarchy hosting the VirtualDisplay WebView.
2. WebView was created with outer application context in some paths; Presentation context is required for display-bound input.
3. UV mapping only used full-panel projection insets; when canvas rect is available it is more accurate for the live texture region.
4. Missing `panelTexOn` / native bridge yields silent no-ops (now toasted).

### Spark AI buttons
Handlers (`snap`, `menu`, `sparkAi`, `sparkManual`, `gameMode`, `sparkHideBar`) existed via `data-act` → `run()` / `acts`, but failures (no APK bridge, hidden bar) lacked clear feedback. Not pure placeholders in code — device path needed reliable native bridge + visible feedback.
