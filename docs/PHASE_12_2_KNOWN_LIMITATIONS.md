# Known limitations

- One native VirtualDisplay WebView: only one live Chromium surface at a time. Other monitors are frames; Focus moves the live surface.
- Many AI sites block iframes, so simultaneous multi-site rendering is not available without multiple WebViews (heavy on Poco).
- Continuous bezels are approximate (coordinated yaw/distance/curvature), not a single seamless GPU mesh strip.
- Device testing required for stereo edge alignment and keyboard hit targets.
