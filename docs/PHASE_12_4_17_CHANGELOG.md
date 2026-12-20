# Phase 12.4.17 — Multi-Workspace Profiles

## Behaviour
- Four built-in profiles: Coding, Research, Entertainment, Productivity
- Switch = save active snapshot → mark panels `_wsHidden` → apply target snapshot → restore visibility
- Same physical CSS3D panels and WebView engines (no recreate)
- Input lock during switch; raycast skips `_wsHidden`
- MFSM.enforceVisibilityOnly respects workspace hide authority

## Persistence
- `localStorage` key `skv-workspaces-v1` (versioned)
- Migrates current layout into Coding on first run
- `saveLayout` / endDrag also refresh active profile snapshot

## UI
- App Bar workspace chip
- Spatial Workspaces panel (`wsSwitcher`)
- More → Window / Settings entries

## Preserved
Phase 12.4.16 `browserInputAvailable`, triple-live, Fixed/SWM/MFSM authority, orientation
