# Phase 10.1 performance

- Voice: no continuous mic except active session; silence timer is Handler-based.
- Hands: still rate-limited; no idle-callback starvation fix should improve interaction reliability, not necessarily max FPS.
- Device FPS not measured in CI.
