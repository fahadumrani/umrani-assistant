package com.umrani.assistant.core

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import com.umrani.assistant.commands.CommandExecutor
import com.umrani.assistant.commands.LocalCommandParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Voice session glue for this build: Android speech recognition captures the
 * command, the local parser maps it to a phone action, the executor runs it,
 * and the reply is shown and spoken. Commands that need the AI brain and are
 * not recognised locally get an honest spoken reply.
 */
object AssistantSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    fun speak(context: Context, text: String) {
        if (text.isBlank()) return
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    tts?.language = when (Prefs.language) {
                        "ur" -> Locale("ur", "PK")
                        "sd" -> Locale("sd")
                        "ps" -> Locale("ps")
                        "pa" -> Locale("pa")
                        else -> Locale.US
                    }
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "umrani")
                }
            }
        } else if (ttsReady) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "umrani")
        }
    }

    fun runCommandText(context: Context, text: String) {
        AssistantBus.addUserLine(text)
        val parsed = LocalCommandParser.parse(text)
        if (parsed == null) {
            val reply = "I can do phone tasks like calls, alarms, torch, Bluetooth and Wi-Fi. " +
                "For questions and chat, add your Gemini API key in Settings."
            AssistantBus.addAssistantLine(reply)
            AssistantBus.setPhase(AssistantPhase.IDLE, "Say 'Hey Umrani'")
            speak(context, reply)
            return
        }
        AssistantBus.setPhase(AssistantPhase.THINKING, "Working…")
        scope.launch {
            val result = CommandExecutor(context.applicationContext).execute(parsed.first, parsed.second)
            AssistantBus.addAssistantLine(result)
            AssistantBus.setPhase(AssistantPhase.IDLE, "Say 'Hey Umrani'")
            speak(context, result)
        }
    }

    fun startListening(context: Context) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            AssistantBus.setPhase(
                AssistantPhase.ERROR,
                "Microphone permission is needed. Tap the mic and allow it."
            )
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            AssistantBus.setPhase(AssistantPhase.ERROR, "Speech recognition is not available on this phone")
            return
        }
        stopListening()
        val sr = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                AssistantBus.setPhase(AssistantPhase.LISTENING, "Listening…")
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                AssistantBus.setAmplitude(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                AssistantBus.setPhase(AssistantPhase.THINKING, "Thinking…")
                AssistantBus.setAmplitude(0f)
            }
            override fun onError(error: Int) {
                AssistantBus.setAmplitude(0f)
                // Destroy so the next tap never hits ERROR_RECOGNIZER_BUSY.
                try { recognizer?.destroy() } catch (_: Exception) {}
                recognizer = null
                val message = when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission is needed. Tap the mic and allow it."
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "I did not catch that. Tap the mic and speak clearly."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Voice needs internet on this phone. Check the connection and try again."
                    SpeechRecognizer.ERROR_AUDIO ->
                        "Microphone problem. Check that no other app is using the mic."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        "Still busy from the last try. Tap the mic again."
                    SpeechRecognizer.ERROR_SERVER ->
                        "Speech service error. Try again in a moment."
                    12, 13 -> // ERROR_LANGUAGE_NOT_SUPPORTED / ERROR_LANGUAGE_UNAVAILABLE
                        "This language is not available for voice on this phone. " +
                            "Change the language in Settings."
                    else -> "Listening stopped (error $error). Tap the mic to try again."
                }
                AssistantBus.setPhase(AssistantPhase.IDLE, message)
            }
            override fun onResults(results: Bundle?) {
                val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = texts?.firstOrNull().orEmpty()
                AssistantBus.setAmplitude(0f)
                if (best.isBlank()) {
                    AssistantBus.setPhase(AssistantPhase.IDLE, "I did not catch that.")
                } else {
                    runCommandText(context, best)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            // Give the speaker time to finish instead of cutting off early.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
            // "auto" = let the phone use its own speech language instead of
            // forcing English, which rejected Urdu speech as no-match.
            when (Prefs.language) {
                "ur" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK")
                "sd" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "sd")
                "ps" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ps")
                "pa" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pa")
                "en" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                else -> Unit
            }
        }
        try {
            sr.startListening(intent)
        } catch (e: Exception) {
            AssistantBus.setPhase(AssistantPhase.ERROR, "Could not start listening: ${e.message}")
        }
    }

    fun stopListening() {
        try { recognizer?.stopListening() } catch (_: Exception) {}
        try { recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
        AssistantBus.setAmplitude(0f)
    }
}
