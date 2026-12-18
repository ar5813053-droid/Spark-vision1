# Phase 12.2 changelog

- Triple curved front monitors: ChatGPT left, Claude center, Grok right (matched height, shared curvature, inward yaw)
- GitHub upper-front monitor
- Spatial App Bar panel under monitors (replaces fixed screen dock)
- Full virtual keyboard: ABC / ?123 / =< with shift, backspace, enter, space
- Keys route to native WebView via typeText when panel live
- Layout version `12.2` one-time migration to new default arrangement
- Slot Focus binds live single WebView to the selected monitor pose

## Root cause of prior bad arrangement
Saved Phase 12 layout (`skv-layout-v1` without version 12.2) restored YouTube/Chrome/Stocks positions instead of the intended AI triple-monitor geometry.
