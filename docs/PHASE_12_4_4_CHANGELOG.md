# Phase 12.4.4 — Unified Spatial Transform & Single-Surface Focus

## Root causes addressed
1. **Upside-down panels** — `uprightFaceToward` applied an unvalidated π Y quaternion multiply (removed). Orientation now uses horizontal `lookAt` + yaw-only strip of roll.
2. **Restore vs quaternion conflict** — `restoreWorkspaceV12` wrote absolute Euler / `lookAt`; now always `reorientPanel` with `orientSchema` migration.
3. **Duplicate surface on focus** — `slotFocus` showed both `web` and slot (only `.wbox` hidden). Now hides the **entire** slot CSS3DObject while live `web` occupies that pose.
4. **GitHub Euler override** — direct `rotation.x = -0.08` replaced with local `userData.rot` + `reorientPanel`.
5. **Hierarchy fiction** — documented Architecture B: panels stay scene children; WorkspaceRoot is pose reference only.

## Layout migration
- Version string: `12.4.4`
- Save field: `orientSchema: 1` (local offsets)
- Legacy saves (`orientSchema` missing/0): positions/sizes kept; rotation offsets reset to upright base
- Invalid/missing layout → `applyDefaultWorkspace()`

## Focus lifecycle
- Focus: lock siblings → open native browser → hide focused slot (`_focusHidden`) → show `web` at slot pose
- Switch: restore previous slot visual, clear `_focusHidden`
- Close: hide slot + hide `web` + clear active slot

## Architecture
- **Orientation authority:** `uprightFaceToward` → base quat → `applyLocalRotOffset` via `reorientPanel`
- **Workspace:** explicit world transforms (B); Fixed mode still capture/apply
