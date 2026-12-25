# Phase 12.4.22 — Reference-Based Stereoscopic VR Rendering

## Reference match (Playa-style screenshots)
- Two large near-circular lens viewports, thin center gap, black surround
- GPU barrel distortion (k1/k2) + mild chromatic aberration on composed RT
- Camera passthrough composited into RT so it receives the same lens warp as WebGL
- Shared mono workspace; optional mild WebGL-only stereoDepth parallax
- CSS3D panels mirrored both eyes with live canvas blit

## Limits
- CSS3D DOM not inside GPU warp (center of lens is least distorted)
- Single rear camera → monocular passthrough
- Physical headset validation required
