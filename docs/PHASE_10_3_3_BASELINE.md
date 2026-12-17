# Phase 10.3.3 baseline

Parent: 10.3.2 @ `2e58bd2`

## Device-tested (user)
- Pinch click works but **inaccurate**
- Scroll works but **not smooth / hard to control**
- Text, keyboard, Spark AI: working — preserve

## Root cause — click offset
1. `panelUVFromProjection` preferred `getBoundingClientRect()` on the CSS3D canvas. Under perspective, that is the **axis-aligned bounding box**, not the true content face → UV stretches wrong with panel tilt.
2. Fallback used **fixed 14%/12% chrome insets** on the full panel AABB, not measured content (`.wcanvas`/`.wbox`) size/position.

## Root cause — scroll feel
1. `injectScroll` applied **both** `ACTION_MOVE` and `WebView.scrollBy` → double motion / jumpy scroll.
2. Hand cursor smoothing + high MOVE rate without classifying click vs drag made small jitters scroll and large moves hard to aim.
