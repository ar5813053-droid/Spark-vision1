package com.skvision.app.ai

import android.app.Activity
import android.webkit.WebView
import android.util.Log
import org.json.JSONObject

/**
 * Orchestrates STT → parse → execute (JS bridge event) → TTS.
 * Microphone only runs while user-triggered listening is active.
 */
class SparkAIManager(
    private val activity: Activity,
    private val webView: WebView
) {
    enum class State { IDLE, LISTENING, PROCESSING, SPEAKING }

    private val stt = SpeechRecognitionManager(activity)
    private val tts = TextToSpeechManager(activity)
    private var state = State.IDLE
    private var pendingConfirm: ParsedCommand? = null
    private var lastExecAt = 0L

    var onState: ((State, String) -> Unit)? = null

    init {
        stt.onListening = { listening ->
            if (listening) setState(State.LISTENING, "Listening…")
        }
        stt.onPartial = { text -> pushEvent("partial", text) }
        stt.onRms = { rms -> pushEvent("rms", rms.toString()) }
        stt.onFinal = { text -> onRecognized(text) }
        stt.onError = { err ->
            setState(State.IDLE, err)
            tts.speak(err)
        }
        tts.onSpeakingChanged = { speaking ->
            if (speaking) setState(State.SPEAKING, "Speaking…")
            else if (state == State.SPEAKING) setState(State.IDLE, "")
        }
    }

    fun isSttAvailable(): Boolean = stt.isAvailable()
    fun isTtsReady(): Boolean = tts.isReady()

    fun startListening() {
        if (state == State.LISTENING) return
        tts.stop()
        setState(State.LISTENING, "Listening…")
        stt.start()
    }

    fun stopListening() {
        stt.stop()
        if (state == State.LISTENING) setState(State.IDLE, "")
    }

    fun manualHtml(): String = CommandRegistry.manualHtmlSections()
    fun commandCount(): Int = CommandRegistry.all.size

    private fun onRecognized(text: String) {
        stt.stop()
        setState(State.PROCESSING, text)
        Log.i("SparkAI", "VOICE_COMMAND_INCOMING $text")
        val now = System.currentTimeMillis()
        if (now - lastExecAt < 400) {
            Log.i("SparkAI", "VOICE_COMMAND_FAILED debounce")
            setState(State.IDLE, "")
            return
        }
        val pending = pendingConfirm
        val parsed = CommandParser.parse(text)
        Log.i("SparkAI", "VOICE_COMMAND_PARSED ${parsed?.command?.id ?: "null"}")
        if (pending != null) {
            if (parsed?.command?.id == "confirm_yes") {
                pendingConfirm = null
                execute(pending)
            } else {
                pendingConfirm = null
                tts.speak("Cancelled.")
                setState(State.IDLE, "Cancelled")
            }
            return
        }
        if (parsed == null) {
            tts.speak("Sorry, I don't understand that command yet.")
            setState(State.IDLE, "Unknown command")
            return
        }
        if (parsed.command.confirm) {
            pendingConfirm = parsed
            tts.speak("Are you sure?")
            setState(State.IDLE, "Confirm?")
            return
        }
        if (parsed.command.id == "stop_listening") {
            tts.speak(parsed.command.response)
            setState(State.IDLE, "")
            return
        }
        execute(parsed)
    }

    private fun execute(parsed: ParsedCommand) {
        lastExecAt = System.currentTimeMillis()
        val payload = JSONObject()
        payload.put("action", parsed.command.jsAction)
        payload.put("id", parsed.command.id)
        for ((k, v) in parsed.params) payload.put(k, v)
        val js = "window.dispatchEvent(new CustomEvent('spark-ai-command',{detail:$payload}));"
        Log.i("SparkAI", "VOICE_COMMAND_EXECUTED ${parsed.command.id} ${parsed.params}")
        activity.runOnUiThread {
            webView.evaluateJavascript(js, null)
        }
        tts.speak(parsed.command.response)
        pushEvent("executed", parsed.command.id)
        setState(State.IDLE, parsed.command.displayName)
    }

    private fun setState(s: State, detail: String) {
        state = s
        onState?.invoke(s, detail)
        pushEvent("state", s.name.lowercase() + "|" + detail)
    }

    private fun pushEvent(type: String, detail: String) {
        val safe = JSONObject.quote(detail)
        val js = "window.dispatchEvent(new CustomEvent('spark-ai',{detail:{type:'$type',text:$safe}}));"
        activity.runOnUiThread {
            webView.evaluateJavascript(js, null)
        }
    }

    fun shutdown() {
        stt.stop()
        tts.shutdown()
    }
}
