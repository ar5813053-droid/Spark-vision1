package com.skvision.app.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * Continuous user-session listening with:
 * - partial transcript accumulation
 * - 3s silence after last speech activity before finalizing
 * - automatic SpeechRecognizer restart (Android ends sessions early)
 * - max session duration
 *
 * Does NOT finalize on the first partial/final chunk alone.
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

    private val silenceMs = 3000L
    private val maxSessionMs = 45_000L
    private val minSpeechMsBeforeSilence = 400L

    private val silenceCheck = object : Runnable {
        override fun run() {
            if (!sessionActive) return
            val now = System.currentTimeMillis()
            if (now - sessionStartedAt > maxSessionMs) {
                finalizeSession("max duration")
                return
            }
            if (bestTranscript.isNotBlank() && lastSpeechAt > 0 &&
                now - lastSpeechAt >= silenceMs &&
                lastSpeechAt - sessionStartedAt >= minSpeechMsBeforeSilence
            ) {
                finalizeSession("silence")
                return
            }
            main.postDelayed(this, 250)
        }
    }

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        main.post {
            sessionActive = true
            bestTranscript = ""
            lastSpeechAt = 0L
            sessionStartedAt = System.currentTimeMillis()
            restarting = false
            main.removeCallbacks(silenceCheck)
            main.post(silenceCheck)
            startEngine()
        }
    }

    fun stop() {
        main.post {
            sessionActive = false
            main.removeCallbacks(silenceCheck)
            destroyEngine()
            onListening?.invoke(false)
        }
    }

    private fun finalizeSession(reason: String) {
        if (!sessionActive) return
        sessionActive = false
        main.removeCallbacks(silenceCheck)
        destroyEngine()
        onListening?.invoke(false)
        val text = bestTranscript.trim()
        if (text.isNotEmpty()) {
            onFinal?.invoke(text)
        } else {
            onError?.invoke("No speech matched")
        }
    }

    private fun noteSpeech(text: String) {
        if (text.isBlank()) return
        // Prefer longer / more complete hypotheses
        if (text.length >= bestTranscript.length || !bestTranscript.contains(text.take(12))) {
            bestTranscript = text
        }
        lastSpeechAt = System.currentTimeMillis()
        onPartial?.invoke(bestTranscript)
    }

    private fun startEngine() {
        if (!sessionActive) return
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
                onListening?.invoke(true)
            }

            override fun onBeginningOfSpeech() {
                lastSpeechAt = System.currentTimeMillis()
            }

            override fun onRmsChanged(rmsdB: Float) {
                onRms?.invoke(rmsdB)
                // Treat strong RMS as activity so brief pauses don't finalize early
                if (rmsdB > 2f) lastSpeechAt = System.currentTimeMillis()
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                // Do not finalize yet — wait silence window; may restart engine
                lastSpeechAt = System.currentTimeMillis()
            }

            override fun onError(error: Int) {
                if (!sessionActive) return
                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        sessionActive = false
                        main.removeCallbacks(silenceCheck)
                        destroyEngine()
                        onListening?.invoke(false)
                        onError?.invoke("Microphone permission denied")
                    }
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_SERVER,
                    SpeechRecognizer.ERROR_AUDIO -> {
                        // Restart while user session still active and silence not elapsed
                        val now = System.currentTimeMillis()
                        val shouldFinalize = bestTranscript.isNotBlank() &&
                            lastSpeechAt > 0 && now - lastSpeechAt >= silenceMs
                        if (shouldFinalize) {
                            finalizeSession("error-after-silence")
                        } else if (sessionActive && now - sessionStartedAt < maxSessionMs) {
                            scheduleRestart()
                        } else if (bestTranscript.isNotBlank()) {
                            finalizeSession("error-with-text")
                        } else {
                            sessionActive = false
                            main.removeCallbacks(silenceCheck)
                            destroyEngine()
                            onListening?.invoke(false)
                            onError?.invoke(errorMessage(error))
                        }
                    }
                    else -> {
                        if (sessionActive) scheduleRestart()
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty()
                if (text.isNotBlank()) noteSpeech(text)
                // Android ended this recognition segment — keep session, wait silence, restart for more speech
                if (sessionActive) {
                    val now = System.currentTimeMillis()
                    if (bestTranscript.isNotBlank() && lastSpeechAt > 0 && now - lastSpeechAt >= silenceMs) {
                        finalizeSession("results-after-silence")
                    } else {
                        scheduleRestart()
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty()
                if (text.isNotBlank()) noteSpeech(text)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toString())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            // Prefer longer utterances when supported
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
        }
        try {
            r.startListening(intent)
            onListening?.invoke(true)
        } catch (e: Exception) {
            onError?.invoke(e.message ?: "Failed to start listening")
            onListening?.invoke(false)
            sessionActive = false
        }
    }

    private fun scheduleRestart() {
        if (!sessionActive || restarting) return
        restarting = true
        main.postDelayed({
            restarting = false
            if (sessionActive) startEngine()
        }, 280)
    }

    private fun destroyEngine() {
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
