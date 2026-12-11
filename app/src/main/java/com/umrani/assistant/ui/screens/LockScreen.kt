package com.umrani.assistant.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.umrani.assistant.core.AssistantBus
import androidx.core.content.ContextCompat
import com.umrani.assistant.core.AssistantPhase
import com.umrani.assistant.core.AssistantSession
import com.umrani.assistant.ui.components.GlassCard
import com.umrani.assistant.ui.components.SoundWave
import com.umrani.assistant.ui.theme.Palette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LockScreen(nav: NavController) {
    val context = LocalContext.current
    val state by AssistantBus.state.collectAsState()
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) AssistantSession.startListening(context)
        else AssistantBus.setPhase(
            AssistantPhase.ERROR,
            "Microphone permission denied. Allow it in Settings to talk."
        )
    }
    val time = remember { SimpleDateFormat("h:mm", Locale.US).format(Date()) }
    val date = remember { SimpleDateFormat("EEEE, d MMMM", Locale.US).format(Date()) }
    Column(
        modifier = Modifier.fillMaxSize().background(Palette.Background).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(36.dp))
        Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = Palette.TextSecondary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(12.dp))
        Text(time, color = Palette.TextPrimary, fontSize = 64.sp, fontWeight = FontWeight.Light)
        Text(date, color = Palette.TextSecondary, fontSize = 16.sp)
        Spacer(Modifier.weight(1f))
        if (state.lastAnswer.isNotBlank()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(state.lastAnswer, color = Palette.TextPrimary, fontSize = 16.sp)
            }
            Spacer(Modifier.height(18.dp))
        }
        SoundWave(
            amplitude = state.amplitude,
            active = state.phase == AssistantPhase.LISTENING,
            modifier = Modifier.fillMaxWidth().height(110.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(state.statusText, color = Palette.IceBlue, fontSize = 16.sp)
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Palette.Teal, Palette.Green, Palette.Orange)))
                .clickable {
                    when {
                        state.phase == AssistantPhase.LISTENING ->
                            AssistantSession.stopListening()
                        ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED ->
                            AssistantSession.startListening(context)
                        else -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Mic, contentDescription = "Talk", tint = Color.White, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text("Say 'Hey Umrani'", color = Palette.TextSecondary, fontSize = 14.sp)
        Spacer(Modifier.height(24.dp))
    }
}
