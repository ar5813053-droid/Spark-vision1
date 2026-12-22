# Phase 12.4.22 — Real VR Rendering

## Architecture
- Shared mono scene state → two equal eye viewports (zero disparity compatibility mode)
- WebGL → RT → GPU barrel distortion (k1/k2) per eye
- CSS3D left originals + right clones with live canvas pixel blit (not bare cloneNode)
- paintSlotFrame before blit so browser textures are current
- Monocular passthrough contain + camScale both eyes
- Hand landmarks: MediaPipe; VR toScr matches eye contain; optional hand diag overlay
- VR Settings / calibration wizard + persistence

## Limits
- CSS3D not in GPU warp path (DOM)
- Single rear camera (no true stereo depth)
- MediaPipe model loads from network unless cached
- Physical headset validation required
