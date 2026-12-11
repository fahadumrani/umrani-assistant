package com.umrani.assistant.core

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.umrani.assistant.MainActivity
import com.umrani.assistant.R

/**
 * Wake word: listens continuously for "Hi" and opens the assistant,
 * ready for the command. Uses the phone's speech recognizer in a loop, so
 * on most phones it needs internet (unless an offline language pack is
 * installed) and it uses some battery. Pauses while a session is active
 * and, if battery saver is on, while the battery is low.
 */
class WakeWordService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var running = false
    private var triggeredAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Prefs.wakeWordEnabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Prefs.wakeWordEnabled || !hasMicPermission()) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundWithNotification()
        if (!running) {
            running = true
            handler.post { listenCycle() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        super.onDestroy()
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun startForegroundWithNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager?.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Wake word",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Listening for 'Hi'" }
            )
        }
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, WakeWordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Umrani is listening")
            .setContentText("Say 'Hi' to open the assistant")
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    /** One listening cycle; restarts itself until stopped or triggered. */
    private fun listenCycle() {
        if (!running) return
        if (!Prefs.wakeWordEnabled || !hasMicPermission()) {
            stopSelf()
            return
        }
        // Pause while the assistant itself is listening/thinking/speaking,
        // and while battery saver says the battery is low.
        if (AssistantBus.state.value.phase != AssistantPhase.IDLE || batteryTooLow()) {
            handler.postDelayed({ listenCycle() }, 1000L)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            handler.postDelayed({ listenCycle() }, 5000L)
            return
        }
        destroyRecognizer()
        val sr = SpeechRecognizer.createSpeechRecognizer(applicationContext)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                val delay = when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        stopSelf(); return
                    }
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_SERVER -> 5000L
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1500L
                    else -> 300L
                }
                handler.postDelayed({ listenCycle() }, delay)
            }

            override fun onResults(results: Bundle?) {
                val texts = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                if (texts.any { isWakePhrase(it) }) onWakeWord()
                else handler.postDelayed({ listenCycle() }, 200L)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val texts = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                if (texts.any { isWakePhrase(it) }) onWakeWord()
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            when (Prefs.language) {
                "ur" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK")
                "sd" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "sd")
                "ps" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ps")
                "pa" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pa")
                "en" -> putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                else -> Unit // auto: phone's own speech language
            }
        }
        try {
            sr.startListening(intent)
        } catch (e: Exception) {
            handler.postDelayed({ listenCycle() }, 1500L)
        }
    }

    private fun isWakePhrase(text: String): Boolean {
        // Wake word is only "Hi" (Fahad's order). Match it as a whole word
        // so words like "this" or "high" do not trigger the assistant.
        val words = text.lowercase().replace(Regex("[^a-z ]"), " ")
            .split(Regex("\\s+")).filter { it.isNotEmpty() }
        return words.any { it in WAKE_VARIANTS }
    }

    private fun onWakeWord() {
        val now = System.currentTimeMillis()
        if (now - triggeredAt < 3000) return // ignore repeat hits from one utterance
        triggeredAt = now
        destroyRecognizer()
        // Short buzz so the user knows it heard them.
        try {
            val vibrator = getSystemService(Vibrator::class.java)
            vibrator?.vibrate(
                VibrationEffect.createOneShot(120L, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } catch (_: Exception) {
        }
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
        )
        AssistantBus.setPhase(AssistantPhase.IDLE, "Listening…")
        // Give the screen a moment to open, then listen for the command.
        handler.postDelayed({ AssistantSession.startListening(applicationContext) }, 700L)
        // Resume wake listening after the session finishes.
        handler.postDelayed({ listenCycle() }, 2000L)
    }

    private fun batteryTooLow(): Boolean {
        if (!Prefs.batterySaverEnabled) return false
        val status = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return false
        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        if (level < 0 || scale <= 0 || plugged != 0) return false
        return level * 100 / scale < 20
    }

    private fun destroyRecognizer() {
        try { recognizer?.cancel() } catch (_: Exception) {}
        try { recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
    }

    companion object {
        private const val CHANNEL_ID = "wake_word"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_STOP = "com.umrani.assistant.STOP_WAKE_WORD"
        private val WAKE_VARIANTS = setOf("hi", "hii")

        /** Starts wake listening if enabled and the mic permission is granted. */
        fun startIfEnabled(context: Context) {
            Prefs.init(context)
            if (!Prefs.wakeWordEnabled) return
            if (ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) != PackageManager.PERMISSION_GRANTED
            ) return
            ContextCompat.startForegroundService(
                context, Intent(context, WakeWordService::class.java)
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordService::class.java))
        }
    }
}
