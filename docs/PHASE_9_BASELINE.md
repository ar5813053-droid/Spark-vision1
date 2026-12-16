# Phase 9 baseline

## Base commit
`feature/phase-8-1-hand-performance` @ `623623b`

## Device notes (user-reported, pre–Phase 9)
| Condition | FPS (Poco X3 Pro) |
|-----------|-------------------|
| No hand | ~40–50 |
| Hand present | ~28–30 |

## Code-identified cost centers
1. MediaPipe on camera (mitigated in 8.1 via low-res canvas)
2. Browser JPEG→Base64→canvas pipeline
3. CSS3D panel count + previous glass/blur/shadow overdraw
4. Balloon game + air-draw + drawFx particle loops
5. WebGL antialias + full DPR

## Phase 9 intent
Remove decorative cost (shadows, glass, games, FX) and keep core spatial features.
