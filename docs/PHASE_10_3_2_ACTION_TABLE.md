# Spark AI bar action table

| Button | data-act | JS handler | Native | Result |
|--------|----------|------------|--------|--------|
| 📷 | snap | acts.snap → snapshot() | none | Captures VR canvas to #shot |
| 🪟 | menu | acts.menu → toggleMenu() | none | Opens workspace menu |
| 🎤 | sparkAi | acts.sparkAi | SKVisionNative.sparkListen/Stop | STT session |
| 📖 | sparkManual | acts.sparkManual → sparkOpenManual() | sparkManualHtml() for body | Floating manual panel |
| ⏸ | gameMode | acts.gameMode | none | handsPaused toggle |
| ✕ | sparkHideBar | acts.sparkHideBar | none | Hides sparkBar panel |

Voice commands still use CommandRegistry → spark-ai-command JS events (Phase 10).
