# Phase 12.3 root causes

## Black rectangles
1. Curved-mode WebGL meshes were created for **slot panels without a live texture** (empty canvas → solid black).
2. Closing a panel only set `element.hidden = true` and left `curveMesh.visible = true` in `glScene`.

## Faded browser content
`updateCurveMesh()` forced `element.style.opacity = '0.15'` on curved panels “to reduce double-image”, which made the CSS3D browser chrome and content unreadable.

## Missing logos
App Bar used emoji / text glyphs only; no local brand assets were bundled.

## Fixes
- Opacity always 1 on panels; curve mesh only for live `web` with `panelTexOn` and valid canvas.
- `hidePanelVisual` / `disposePanelMesh` on close; per-frame mesh hide when panel hidden.
- Slot monitors use coordinated yaw for “curved triple” look without empty black meshes.
- Local SVG data-URI logos for ChatGPT, Claude, Grok, GitHub, YouTube, Chrome, Gemini, Maps, Stocks, Library, Settings.
