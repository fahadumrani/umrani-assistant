package com.umrani.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.umrani.assistant.core.AssistantSession
import com.umrani.assistant.core.Prefs
import com.umrani.assistant.ui.AssistantNavHost
import com.umrani.assistant.ui.theme.Palette
import com.umrani.assistant.ui.theme.UmraniTheme

/** Assistant surface shown over the lock screen. */
class LockAssistantActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        setContent {
            UmraniTheme {
                Surface(modifier = Modifier.fillMaxSize().background(Palette.Background)) {
                    AssistantNavHost(startOnLockScreen = true)
                }
            }
        }
        if (intent?.getBooleanExtra("wake", false) == true) {
            AssistantSession.startListening(this)
        }
    }
}
