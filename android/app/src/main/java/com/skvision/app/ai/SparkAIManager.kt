package com.skvision.app.ai

import android.app.Activity
import android.webkit.WebView
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import com.skvision.app.ai.agent.AgentState
import com.skvision.app.ai.agent.ClarificationManager
import com.skvision.app.ai.agent.IntentRouter
import com.skvision.app.ai.agent.SecurityGuard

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
    private val clarifier = ClarificationManager()
    private var agentState = AgentState.IDLE
    private var contextApp: String? = null
    private var cancelled = false
    private var lastStatus: String = ""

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

    
    fun stopAgent() {
        cancelled = true
        clarifier.clear()
        pendingConfirm = null
        agentState = AgentState.CANCELLED
        setState(State.IDLE, "Stopped")
        tts.speak("Stopped")
        pushAgent("CANCELLED", "Stopped")
        cancelled = false
        agentState = AgentState.IDLE
    }

    fun agentStatus(): String = lastStatus

    private fun pushAgent(state: String, detail: String) {
        lastStatus = detail
        try {
            val payload = JSONObject()
                .put("type", "agent")
                .put("state", state)
                .put("detail", detail)
                .put("contextApp", contextApp ?: "")
            val js = "window.dispatchEvent(new CustomEvent('spark-ai',{detail:$payload}));"
            activity.runOnUiThread {
                webView.evaluateJavascript(js, null)
            }
        } catch (_: Exception) {}
    }

    private fun handleAgentUtterance(text: String): Boolean {
        cancelled = false
        // Clarification short answer
        val resolved = clarifier.resolveShortAnswer(text)
        if (resolved == "__cancel__") {
            tts.speak("Cancelled")
            pushAgent("CANCELLED", "Cancelled")
            agentState = AgentState.IDLE
            setState(State.IDLE, "")
            return true
        }
        val pending = clarifier.pending
        if (pending != null && resolved != null) {
            val merged = pending.originalText + " " + resolved
            clarifier.clear()
            return handleAgentUtterance(merged)
        }
        if (pending != null && resolved == null) {
            // still waiting
            val intent = IntentRouter.route(text, contextApp)
            if (intent.name != "unknown" && intent.name != pending.intent) {
                clarifier.clear()
                // fall through as new command
            } else {
                tts.speak("Please choose: " + pending.options.joinToString(" or "))
                pushAgent("WAITING_FOR_CLARIFICATION", pending.options.joinToString(", "))
                setState(State.IDLE, "")
                return true
            }
        }

        agentState = AgentState.UNDERSTANDING
        pushAgent("UNDERSTANDING", text)
        if (SecurityGuard.looksSensitiveRequest(text)) {
            agentState = AgentState.WAITING_FOR_USER
            tts.speak("For your security, I can't enter sensitive information. Please enter it manually.")
            pushAgent("WAITING_FOR_USER", "Manual sensitive input required")
            // Ask JS to open keyboard
            pushEvent("open_keyboard", "sensitive")
            setState(State.IDLE, "")
            return true
        }

        val intent = IntentRouter.route(text, contextApp)
        if (intent.name == "stop_agent") {
            stopAgent()
            return true
        }
        if (intent.name == "status") {
            tts.speak(if (lastStatus.isBlank()) "I'm idle" else lastStatus)
            setState(State.IDLE, "")
            return true
        }
        if (intent.name == "unknown") {
            return false // fall back to deterministic parser
        }

        if (intent.ambiguousApps.isNotEmpty() && intent.slots["app"].isNullOrBlank()) {
            agentState = AgentState.WAITING_FOR_CLARIFICATION
            clarifier.ask(
                taskId = System.currentTimeMillis().toString(),
                original = text,
                intent = intent.name,
                options = intent.ambiguousApps
            )
            tts.speak("Which application's settings should I open?")
            pushAgent("WAITING_FOR_CLARIFICATION", intent.ambiguousApps.joinToString(", "))
            setState(State.IDLE, "")
            return true
        }

        intent.slots["app"]?.let { contextApp = it }
        agentState = AgentState.EXECUTING
        pushAgent("EXECUTING", intent.name)
        // Dispatch structured agent action to JS for spatial execution
        try {
            val payload = JSONObject()
                .put("type", "agent_action")
                .put("intent", intent.name)
                .put("slots", JSONObject().also { o -> intent.slots.forEach { (k,v) -> o.put(k, v) } })
                .put("contextApp", contextApp ?: "")
            val js = "window.dispatchEvent(new CustomEvent('spark-ai',{detail:$payload}));"
            activity.runOnUiThread { webView.evaluateJavascript(js, null) }
        } catch (e: Exception) {
            Log.w("SparkAI", "agent dispatch", e)
        }
        val spoken = when (intent.name) {
            "open_app" -> "Opening ${intent.slots["app"]}"
            "youtube_search" -> "Searching YouTube"
            "open_settings" -> "Opening settings"
            "read_page" -> "Reading the page"
            "send_message" -> "Sending message"
            "music_play" -> "Playing music"
            "list_windows" -> "Checking open windows"
            else -> "Working on it"
        }
        tts.speak(spoken)
        setState(State.IDLE, "")
        agentState = AgentState.COMPLETED
        pushAgent("COMPLETED", spoken)
        return true
    }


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
        // Phase 12.4.19 agent path (clarification + NLU) before deterministic commands
        if (handleAgentUtterance(text)) {
            lastExecAt = now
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
