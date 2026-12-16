# Phase 10.2 changelog

## Voice execution
- Silence based only on real speech events (begin/partial/results), **not ambient RMS**
- After a recognition segment ends, **do not** auto-restart forever; silence timer finalizes
- Restart only if speech continues within the silence window
- Finalize once → parse → execute → **do not** reopen mic
- Session logging tags: VOICE_SESSION_STARTED, VOICE_PARTIAL_RESULT, VOICE_FINAL_SEGMENT, VOICE_SILENCE_TIMER_*, VOICE_FINALIZED, VOICE_COMMAND_PARSED, VOICE_COMMAND_EXECUTED
- Compound parse: "open youtube and search for …"

## Performance
- Single hand inference path (removed double track per frame)
- Higher default HAND_EVERY; longer min intervals under high frameMs / low FPS
- Dynamic inference resolution down to 256×192 under load
- Skeleton draw skipped in Performance mode unless pinching
