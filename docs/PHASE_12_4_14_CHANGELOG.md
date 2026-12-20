# Phase 12.4.14 — Spatial Orientation, Unified Window System & Launcher

## Orientation
- `faceUserQuaternion`: yaw toward camera, pitch clamped ±0.55 rad, zero roll
- `orientTowardUser`: slerp during drag
- `uprightFaceToward` / `reorientPanel` face camera (not world origin)
- Applies to all CSS3D panels (monitors, keyboard, app bar, notif, etc.)

## More / Library
- Categories: All, Apps, Media, Window, Settings
- Grid cells with logos; horizontal category swipe

## Resize
- Pinch projected onto panel plane (local coordinates)
- Aspect-preserving BR growth; position fixed

## Notifications
- Spatial `notifPanel` CSS3D window
- Screen `#notifStack` hidden
- Cards route into panel body

## Preserved
Phase 12.4.12 Fixed ON locals authority / enforceVisibilityOnly / syncPanelAuthority
