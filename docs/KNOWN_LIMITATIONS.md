# Known Limitations — Phase 4

1. **Not zero-copy GPU texture** into Three.js — impossible while the frontend lives in Chromium WebView without a native compositor rewrite.
2. **Frame path is JPEG ~15 FPS** — visible compression and lag vs a true SurfaceTexture mesh.
3. **Presentation / VirtualDisplay** behavior varies by OEM; some devices may fail `createVirtualDisplay` or restrict Presentation.
4. **Typing** uses JS injection into the focused DOM node — not a full IME experience.
5. **Fullscreen video inside the panel** may not expand correctly at 1280×720 capture.
6. **Single panel engine** instance in the prototype (not N independent textured tabs).
7. **No device metrics** yet — see PERFORMANCE_REPORT.
8. Sites may still detect WebView and limit login; Chrome UA reduces but does not eliminate this.
