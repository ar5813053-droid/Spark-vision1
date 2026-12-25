# Phase 12.4.23 — Full-Screen Stereo Camera Passthrough Restoration

## Root cause of black screens
1. Passthrough depended on Three.js VideoTexture inside a WebGLRenderTarget — often fails/blank in Android WebView.
2. Eye viewports were forced to a small square diameter, leaving large black margins.
3. FX canvas was filled black; when VideoTexture failed, both eyes stayed black.
4. CSS hid `#cam` and assumed manual paint, but reliable paint path was removed.

## Fix
- Primary passthrough: `fx.drawImage(cam, …)` cover-fill into **both** large eye rects every frame.
- Eye rects fill nearly each half (rounded lenses, not tiny circles).
- WebGL virtual layer is transparent on top; mild optional RT distortion only for GL.
- VR ON forces `room` world + `cam.play()`.
- Diagnostic fill if camera has no frames yet.
