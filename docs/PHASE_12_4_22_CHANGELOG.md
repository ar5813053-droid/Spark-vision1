# Phase 12.4.22 — VR Black Screen / Missing Stereo Fix

## Root cause
Default lens "distortion" painted heavy radial gradients on the FX canvas over each eye half, leaving only a small clear circle (black elsewhere). That matched the device report: two small circles, mostly black.

## Fix
- Default distortion = 0; mild vignette only if user raises strength
- Paint monocular camera into **both** eye halves on FX
- Optional stereo test grid (L/R full rectangles)
- No circular clip-path on #world
- Transparent WebGL clear so passthrough shows through
