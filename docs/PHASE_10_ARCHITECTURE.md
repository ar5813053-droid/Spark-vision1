# Spark AI architecture

```
User taps mic → RECORD_AUDIO if needed
  → SpeechRecognitionManager (Android SpeechRecognizer)
  → CommandParser (deterministic phrase match)
  → CommandRegistry
  → SparkAIManager.execute → evaluateJavascript spark-ai-command
  → index.html handler → existing acts / openWeb / panel ops
  → TextToSpeechManager confirmation
```

No cloud LLM. CommandRegistry is the only command list (manual generated from it).
