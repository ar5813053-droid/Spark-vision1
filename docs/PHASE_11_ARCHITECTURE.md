# Phase 11 architecture

## Resize
Edge hit zones (`.rz`) on each panel. Gesture mode `resize` adjusts `panelW`/`panelH` independently; min/max clamps. WebView remains 1280×720; visual panel scales (UV still 0–1). Avoids expensive VirtualDisplay recreation.

## Curved monitors
When `userData.surface.type === 'curved'`, a subdivided `PlaneGeometry` is bent and textured from the browser canvas in `glScene`. Interaction uses `Raycaster` UV on the mesh. CSS3D panel opacity reduced to avoid double drawing. Flat mode hides the mesh.

## Rotation
Toolbar: left/right/tilt/reset. Edge handles + drag. `userData.rot` drives `CSS3DObject.rotation` and curve mesh quaternion.

## Notifications
`SkNotificationListener` (NotificationListenerService) → Base64 payload → JS cards in `#notifStack`. Swipe dismiss can call `cancelNotification`. Local only; no network upload.
