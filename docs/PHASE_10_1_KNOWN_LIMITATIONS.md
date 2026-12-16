# Phase 10.1 limitations

- OEM SpeechRecognizer still may require network.
- 3s silence is client-side after Android segment ends; very long single-breath utterances still depend on the speech service.
- Hand tracking remains MediaPipe in-WebView; heavy load can reduce FPS (Phase 8/8.1 profiles still apply).
