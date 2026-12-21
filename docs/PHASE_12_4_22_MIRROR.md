# Phase 12.4.22 — Exact VR Box Screen Mirroring

## Root causes (prior stereo attempt)
- Per-eye StereoCamera parallax → different projections, clipping
- CSS3D clones without canvas blit → black browser panels on one eye

## This build
- Monoscopic SBS: same mono camera rendered into left and right halves
- WebGL twice with identical camera
- CSS3D left (originals) + right (clones with live canvas pixel copy)
- No IPD/parallax/vignette
- Hand scale still uses half-width cover matching passthrough
