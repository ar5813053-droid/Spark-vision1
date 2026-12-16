# Phase 10.3 baseline

Parent: Phase 10.2 @ `82acb16`

## Root causes
1. **Spark AI bar/manual** used `position:fixed` screen HUD, not CSS3DObject panels — not true floating VR windows, weak stereo integration.
2. **Browser hand clicks** relied on `canvas.getBoundingClientRect()` under CSS3D, which is often wrong in VR projection; UV mapping failed → pinches became window-drags or no-ops.
3. Buttons on the fixed bar were easy to miss with hand `elementFromPoint` in 3D.

## User measurements (pre-10.3)
Idle ~40–45 FPS; hands+windows ~15–20 FPS.
