# Phase 10.3.3 changelog

- Ray–plane intersection → panel local XY → measured content rect → UV (no AABB chrome guess)
- Content rect from `.wcanvas`/`.wbox` layout offsets
- Scroll = continuous pointer MOVE only; removed dual `scrollBy`
- Click vs scroll: accumulate drag distance; stable click releases at down UV if movement small
- Slightly higher smoothing gain while panel-dragging for less lag
- Optional Touch coord marker + menu toggle for diagnostics
