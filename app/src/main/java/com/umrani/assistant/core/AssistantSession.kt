package com.umrani.assistant.core

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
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
                AssistantBus.setPhase(
                    AssistantPhase.IDLE,
                    if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    ) "I did not catch that. Tap the mic and try again."
                    else "Listening stopped. Tap the mic to try again."
                )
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
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                when (Prefs.language) {
                    "ur" -> "ur-PK"; "sd" -> "sd"; "ps" -> "ps"; "pa" -> "pa"; else -> "en-US"
                }
            )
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
