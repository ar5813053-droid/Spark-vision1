# SK Vision — Phase 2 Changelog (YouTube + Google + Browser)

Date: 2026-12-15

## Goal

Improve YouTube browsing/playback paths, default Google Search, and Chrome-like browser controls **without** redesigning UI, VR, hand tracking, or unrelated features.

## Browser panel

- Toolbar: **Back**, **Forward**, **Reload**, **Home**, **Open in Chrome**, Touch, Close (same glass bar style).
- Loading overlay (`.wload`) while iframe navigates; auto-clears on load or timeout.
- Tip text updated for embedding blocks (Google, YouTube, banks, etc.).
- Quick links: Google, YouTube, YT Search, Wikipedia, Maps, HN, Example.
- History: `webHist` + `webFwd` for true back/forward.
- **Home** → `https://www.google.com/`.
- External open label: **Open in Chrome** (was Safari).

## Navigation / search

- `isLikelyUrl()` / `resolveNav()`:
  - Full `http(s)` URLs open as-is.
  - Host-like strings get `https://`.
  - Everything else → **Google Search** (`https://www.google.com/search?q=…`).
- Menu Browser field placeholder: “Google search or website URL”; **Go** + Enter key.
- Keyboard **Search / Go** uses the same resolver.
- YT Search chip uses Menu/Keyboard text when the URL ends with `search_query=`.

## YouTube

- Existing embed player + `parseId` / `loadYT` / postMessage controls **preserved**.
- Stronger `parseId` (shorts, embed, live, `/v/`, URL `v=`).
- `loadYT`: validates id, `fs=1`, load/error toasts, opens player panel if hidden.
- Watch URLs passed to `openWeb` auto-route to the **VR YouTube panel** via `loadYT`.
- Menu **YouTube**: paste link / id / **search words** → Play embed or open `m.youtube.com` search.
- Keyboard **Play YT link**: id → player; free text → YouTube mobile search in browser.
- App ring: **YT Browse** opens mobile YouTube in the browser panel.
- Menu: **YouTube player** + **Browse YouTube**.

## Explicitly not done (policy / platform)

- No ad blocking, DRM stripping, or offline download.
- No claim of a full Chrome engine inside an iframe.
- Sites that send `X-Frame-Options` / CSP `frame-ancestors` still show blank; **Open in Chrome** is the supported path.

## Untouched

- Three.js / CSS3D, hand tracking, camera passthrough, world modes, games, draw, Spotify, stocks, PS5 cast, layout save, colors, spacing, panel distances.
