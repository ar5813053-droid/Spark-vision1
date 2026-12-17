# Performance report

| Scenario | Target | Measured in this environment |
|----------|--------|------------------------------|
| No browser, hands on | ~60 FPS | **NOT MEASURED** (no Poco) |
| One browser + hands | ~40–45 FPS | **NOT MEASURED** |
| Three windows + hands | ~40 FPS | **NOT MEASURED** |
| + voice | — | **NOT MEASURED** |

Code-side expectations (not device proof): less CSS3D work for hidden panels; fewer JPEG decodes under load; fewer idle MediaPipe ticks.
