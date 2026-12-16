package com.skvision.app.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale
import java.util.UUID

/**
 * Phase 10.2 session model:
 * - One user session per mic tap
 * - Accumulate transcript across Android segments
 * - 3s silence after last *speech* (not ambient RMS) → finalize once
 * - Do NOT auto-restart mic after finalize
 * - Restart engine only if more speech arrives before silence timeout
 */
class SpeechRecognitionManager(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    private val main = Handler(Looper.getMainLooper())

    var onPartial: ((String) -> Unit)? = null
    var onFinal: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    var onListening: ((Boolean) -> Unit)? = null
    var onRms: ((Float) -> Unit)? = null

    private var sessionActive = false
    private var bestTranscript = ""
    private var lastSpeechAt = 0L
    private var sessionStartedAt = 0L
    private var restarting = false
    private var finalized = false
    private var engineRunning = false
    private var sessionId = ""
    private var heardSpeech = false

    private val silenceMs = 3000L
    private val maxSessionMs = 45_000L

    private val silenceCheck = object : Runnable {
        override fun run() {
            if (!sessionActive || finalized) return
            val now = System.currentTimeMillis()
            if (now - sessionStartedAt > maxSessionMs) {
                log("VOICE_FINALIZED", "max_duration")
                finalizeSession()
                return
            }
            // Only finalize after we actually heard speech, then 3s quiet
            if (heardSpeech && bestTranscript.isNotBlank() && lastSpeechAt > 0 &&
                now - lastSpeechAt >= silenceMs
            ) {
                log("VOICE_FINALIZED", "silence")
                finalizeSession()
                return
            }
            main.postDelayed(this, 200)
        }
    }

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        main.post {
            sessionId = UUID.randomUUID().toString().take(8)
            sessionActive = true
            finalized = false
            bestTranscript = ""
            lastSpeechAt = 0L
            heardSpeech = false
            restarting = false
            sessionStartedAt = System.currentTimeMillis()
            main.removeCallbacks(silenceCheck)
            main.post(silenceCheck)
            log("VOICE_SESSION_STARTED", sessionId)
            startEngine()
        }
    }

    fun stop() {
        main.post {
            log("VOICE_SESSION_CANCELLED", sessionId)
            sessionActive = false
            finalized = true
            main.removeCallbacks(silenceCheck)
            destroyEngine()
            onListening?.invoke(false)
        }
    }

    private fun finalizeSession() {
        if (finalized) return
        finalized = true
        sessionActive = false
        main.removeCallbacks(silenceCheck)
        destroyEngine()
        onListening?.invoke(false)
        val text = bestTranscript.trim()
        if (text.isNotEmpty()) {
            log("VOICE_FINAL_TEXT", text)
            onFinal?.invoke(text)
        } else {
            log("VOICE_COMMAND_FAILED", "empty")
            onError?.invoke("No speech matched")
        }
    }

    private fun noteSpeech(text: String, source: String) {
        if (text.isBlank() || finalized || !sessionActive) return
        val prev = lastSpeechAt
        // Prefer longer hypotheses; avoid shrinking to a shorter fragment
        if (text.length >= bestTranscript.length) {
            bestTranscript = text
        } else if (!bestTranscript.contains(text, ignoreCase = true) && text.length > 8) {
            // Append new segment if it looks like continuation
            bestTranscript = (bestTranscript + " " + text).trim()
        }
        heardSpeech = true
        lastSpeechAt = System.currentTimeMillis()
        if (prev > 0 && lastSpeechAt - prev < silenceMs) {
            log("VOICE_SILENCE_TIMER_RESET", source)
        } else {
            log("VOICE_SILENCE_TIMER_STARTED", source)
        }
        log("VOICE_PARTIAL_RESULT", bestTranscript)
        onPartial?.invoke(bestTranscript)
    }

    private fun startEngine() {
        if (!sessionActive || finalized) return
        destroyEngine()
        if (!isAvailable()) {
            sessionActive = false
            onError?.invoke("Speech recognition is not available on this device.")
            return
        }
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                engineRunning = true
                onListening?.invoke(true)
            }

            override fun onBeginningOfSpeech() {
                heardSpeech = true
                lastSpeechAt = System.currentTimeMillis()
                log("VOICE_SPEECH_BEGIN", sessionId)
            }

            override fun onRmsChanged(rmsdB: Float) {
                onRms?.invoke(rmsdB)
                // Do NOT treat ambient RMS as speech — that blocked finalization on device
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                log("VOICE_SPEECH_END", sessionId)
                // Keep lastSpeechAt; silence timer decides finalization
            }

            override fun onError(error: Int) {
                engineRunning = false
                if (!sessionActive || finalized) return
                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        finalized = true
                        sessionActive = false
                        main.removeCallbacks(silenceCheck)
                        destroyEngine()
                        onListening?.invoke(false)
                        onError?.invoke("Microphone permission denied")
                    }
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        // If we already have text, wait for silence; else allow one restart
                        if (heardSpeech && bestTranscript.isNotBlank()) {
                            log("VOICE_SEGMENT_END", "no_match_with_text")
                            // do not restart; silence timer will finalize
                        } else if (System.currentTimeMillis() - sessionStartedAt < maxSessionMs) {
                            scheduleRestart("timeout_empty")
                        } else {
                            finalizeSession()
                        }
                    }
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        if (heardSpeech && bestTranscript.isNotBlank()) {
                            // Let silence finish rather than loop forever
                            log("VOICE_SEGMENT_END", "client_busy_with_text")
                        } else {
                            scheduleRestart("client")
                        }
                    }
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_SERVER,
                    SpeechRecognizer.ERROR_AUDIO -> {
                        if (bestTranscript.isNotBlank()) {
                            log("VOICE_FINALIZED", "network_with_text")
                            finalizeSession()
                        } else {
                            sessionActive = false
                            finalized = true
                            main.removeCallbacks(silenceCheck)
                            destroyEngine()
                            onListening?.invoke(false)
                            onError?.invoke(errorMessage(error))
                        }
                    }
                    else -> {
                        if (bestTranscript.isNotBlank()) finalizeSession()
                        else scheduleRestart("other")
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                engineRunning = false
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty()
                log("VOICE_FINAL_SEGMENT", text)
                if (text.isNotBlank()) noteSpeech(text, "results")
                // Critical: do NOT auto-restart here. Silence timer owns finalization.
                // Only restart if user keeps talking before silence elapses (see scheduleSpeechWatch).
                scheduleSpeechWatch()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty()
                if (text.isNotBlank()) noteSpeech(text, "partial")
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toString())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
        }
        try {
            r.startListening(intent)
            engineRunning = true
            onListening?.invoke(true)
        } catch (e: Exception) {
            engineRunning = false
            onError?.invoke(e.message ?: "Failed to start listening")
            onListening?.invoke(false)
            sessionActive = false
            finalized = true
        }
    }

    /** If silence not reached yet, allow one more engine start when Android ends a segment early mid-utterance. */
    private fun scheduleSpeechWatch() {
        if (!sessionActive || finalized) return
        main.postDelayed({
            if (!sessionActive || finalized || engineRunning) return@postDelayed
            val now = System.currentTimeMillis()
            // Still within silence window and recently heard speech → user may continue talking
            if (heardSpeech && now - lastSpeechAt < silenceMs && now - sessionStartedAt < maxSessionMs) {
                // Only restart if silence not about to finalize (still speaking recently)
                if (now - lastSpeechAt < 1200L) {
                    scheduleRestart("continue")
                }
            }
        }, 400)
    }

    private fun scheduleRestart(why: String) {
        if (!sessionActive || finalized || restarting) return
        restarting = true
        log("VOICE_ENGINE_RESTART", why)
        main.postDelayed({
            restarting = false
            if (sessionActive && !finalized) startEngine()
        }, 300)
    }

    private fun destroyEngine() {
        engineRunning = false
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {
        }
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
        }
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    private fun log(tag: String, msg: String) {
        Log.i("SparkAI", "$tag sid=$sessionId $msg")
    }

    private fun errorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio error"
        SpeechRecognizer.ERROR_CLIENT -> "Client error"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission denied"
        SpeechRecognizer.ERROR_NETWORK -> "Network error for speech recognition"
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
        SpeechRecognizer.ERROR_NO_MATCH -> "No speech matched"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy"
        SpeechRecognizer.ERROR_SERVER -> "Speech server error"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
        else -> "Recognition error ($error)"
    }
}
