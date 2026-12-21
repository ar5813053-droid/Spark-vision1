# Phase 12.4.22 — Real VR Box Optical Rendering

## Root causes (prior builds)
1. Vignette mistaken for lens correction → two black circles
2. StereoCamera parallax → mismatched eyes / black clones
3. cloneNode without canvas blit → black browser panels
4. Hand `toScr` used full-width cover vs half-eye contain → huge hands
5. No GPU barrel distortion

## This build
- Mono shared workspace → two equal eye rects (reference SBS layout)
- WebGLRenderTarget + fragment barrel distortion (k1/k2, lens center, scale)
- CSS3D identical both eyes via clones + live canvas blit (no extra WebViews)
- Passthrough contain + camScale (monocular, both eyes)
- Hand scale matched to eye rects; MediaPipe unchanged
- VR Calibration wizard (distort, IPD, align, camera, hand, grid, reset)
- Landscape + immersive from 12.4.21 native setVrMode

## Limits
- CSS3D panels are not GPU-warped (DOM); only WebGL path is barrel-distorted
- Single rear camera → monocular passthrough, not true stereo depth
- Physical headset validation required for optical comfort
