package com.umrani.assistant.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.umrani.assistant.core.AssistantBus
import com.umrani.assistant.core.AssistantPhase
import com.umrani.assistant.core.AssistantSession
import com.umrani.assistant.core.Prefs
import com.umrani.assistant.ui.Routes
import com.umrani.assistant.ui.components.SoundWave
import com.umrani.assistant.ui.theme.Palette
import java.util.Calendar

@Composable
fun HomeScreen(nav: NavController) {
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
    val listState = rememberLazyListState()
    LaunchedEffect(state.transcript.size) {
        if (state.transcript.isNotEmpty()) {
            listState.animateScrollToItem(state.transcript.size - 1)
        }
    }
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning,"
            in 12..16 -> "Good afternoon,"
            else -> "Good evening,"
        }
    }
    Column(
        modifier = Modifier.fillMaxSize().background(Palette.Background).padding(20.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(greeting, color = Palette.TextSecondary, fontSize = 16.sp)
                Text(Prefs.userName, color = Palette.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = Palette.TextSecondary)
            }
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Palette.Card)
                    .border(1.dp, Palette.CardBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    Prefs.userName.firstOrNull()?.uppercase() ?: "F",
                    color = Palette.IceBlue, fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        SoundWave(
            amplitude = state.amplitude,
            active = state.phase == AssistantPhase.LISTENING || state.phase == AssistantPhase.SPEAKING,
            modifier = Modifier.fillMaxWidth().height(150.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            state.statusText,
            color = Palette.IceBlue,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(Modifier.height(14.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.transcript) { line ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (line.fromUser) Arrangement.End else Arrangement.Start
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (line.fromUser) Palette.Teal else Palette.Card)
                            .then(
                                if (line.fromUser) Modifier
                                else Modifier.border(1.dp, Palette.CardBorder, RoundedCornerShape(20.dp))
                            )
                            .padding(horizontal = 16.dp, vertical = 11.dp)
                    ) {
                        Text(line.text, color = if (line.fromUser) Color.White else Palette.TextPrimary, fontSize = 15.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Turn on Bluetooth", "Set alarm", "Torch on").forEach { chip ->
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Palette.Card)
                        .border(1.dp, Palette.CardBorder, RoundedCornerShape(50))
                        .clickable { AssistantSession.runCommandText(context, chip) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(chip, color = Palette.TextPrimary, fontSize = 14.sp)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier
                .size(76.dp)
                .align(Alignment.CenterHorizontally)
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
            Icon(Icons.Filled.Mic, contentDescription = "Talk", tint = Color.White, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Say 'Hey Umrani'",
            color = Palette.TextSecondary,
            fontSize = 14.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}
