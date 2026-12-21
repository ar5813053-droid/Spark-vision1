# Phase 12.4.22 — Stereo Windows & Hand Scale

## Root causes
1. **Windows in one eye**: CSS3D used a single full-screen cyclopean render. Each headset lens sees half the phone; panels projected only into one optical half.
2. **Huge hands**: `toScr` used full-width cover scale while VR passthrough used **per-half** cover scale (~2× mismatch).

## Fix
- Left CSS3DRenderer (50% width) + right CSS3DRenderer with visual clones of panels
- Per-eye `StereoCamera` for CSS3D parallax; no extra WebViews
- `toScr` uses half-width cover scale in VR; dual-eye hand drawing
- Adjustable `VR.handScale`

## Limits
- Right-eye panels are non-interactive clones (input still mono-mapped)
- Clone sync is per-frame transform only (not live canvas re-paint of every pixel inside clones — browser slotLive canvases may need focus for live texture on clones)
