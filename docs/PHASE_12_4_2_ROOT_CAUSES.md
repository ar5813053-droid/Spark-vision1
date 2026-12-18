# Phase 12.4.2 — Spatial transform reconstruction

## Coordinate convention
- World up: **+Y**
- Camera forward: Three.js default (**−Z** in camera space)
- Panel faces user with **upright** orientation (no roll): horizontal direction toward world origin / camera, then local euler offsets in `userData.rot`
- `userData.baseQuat`: upright facing before local offsets
- Position (XYZ) and orientation are **independent**

## Hierarchy
Camera (head) → optional WorkspaceRoot (Fixed ON only) → individual CSS3D panels  
Curve mesh (when live web) mirrors panel world pose via `syncCurveMeshXform` only.

## Root causes

### Workspace behind the user
Default placement used `flatFwd()` / `place()` at a moment when heading was wrong, and/or `lookAt(0,0,0)` + absolute euler overwrite left panels facing the wrong way. Fixed by **orientation-gated boot** (12.4.1) and **`placeRelativeToView()`** after valid heading using upright face.

### Upside-down panels
`lookAt(0,0,0)` without a locked world-up, combined with **`rotatePanel` writing absolute `rotation.x/y`**, destroyed the base facing and introduced roll/flip. Fixed with **`uprightFaceToward` + local rot offsets only**.

### Curve / Rotate / Flip moving panels
- `rotatePanel` replaced world orientation with absolute euler (panel stopped facing user → looked “moved”).
- Curve path could leave mesh/CSS3D out of sync.
Fixed: freeze **position** around each op; only mutate `userData.rot` or `userData.surface`; `assertWorkspaceStable`.

### Close moves entire workspace
Close itself only hid panels, but missing transform locks allowed concurrent Fixed/sync/`front` paths to drift siblings. Fixed: **lock/restore all other panels** around `slotClose` / `wClose`; no `front()`; workspace invariant checks.

### Structural bug fixed in this phase
`sparkCloseManual` incorrectly contained a second `const tutorial = makePanel(...)` (new panel on every close). Removed.
