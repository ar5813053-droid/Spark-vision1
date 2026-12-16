# Phase 10.3.1 changelog

- MotionEvent SOURCE_TOUCHSCREEN; dispatch to Presentation decorView, root, and WebView
- Presentation WebView uses Presentation context + explicit measure/layout
- clickDomAt assists focus only (MotionEvent remains primary click path)
- input-focus state opens on-screen keyboard panel
- UV: prefer live `.wcanvas` rect, fallback projected panel content inset
- sendBrowserPointer user-visible errors when panel not live
- Spark AI acts: toasts for mic/manual/hide/screenshot outcomes
