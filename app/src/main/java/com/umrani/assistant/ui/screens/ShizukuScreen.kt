package com.umrani.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.umrani.assistant.shizuku.ShizukuManager
import com.umrani.assistant.ui.components.GlassCard
import com.umrani.assistant.ui.components.PrimaryButton
import com.umrani.assistant.ui.components.ScreenTitle
import com.umrani.assistant.ui.components.SectionSpacer
import com.umrani.assistant.ui.components.StatusDot
import com.umrani.assistant.ui.theme.Palette
import kotlinx.coroutines.delay

@Composable
fun ShizukuScreen(nav: NavController) {
    var running by remember { mutableStateOf(false) }
    var permitted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            running = ShizukuManager.isRunning()
            permitted = running && ShizukuManager.hasPermission()
            delay(1500)
        }
    }
    Column(
        Modifier.fillMaxSize().background(Palette.Background).padding(horizontal = 16.dp)
    ) {
        ScreenTitle("Shizuku") { nav.popBackStack() }
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(running)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (running) "Shizuku is running" else "Shizuku is not running",
                        color = Palette.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        running && permitted ->
                            "All set. Wi-Fi, Bluetooth, hotspot and mobile data can be switched by voice, without touching the phone."
                        running ->
                            "Shizuku is running but this app has no permission yet. Tap the button below and allow it."
                        else ->
                            "Shizuku gives the assistant the power to switch Wi-Fi and Bluetooth by voice. Without it, Android asks for one tap each time."
                    },
                    color = Palette.TextSecondary, fontSize = 14.sp
                )
            }
        }
        SectionSpacer()
        if (running && !permitted) {
            PrimaryButton("Allow Shizuku permission", Modifier.fillMaxWidth()) {
                ShizukuManager.requestPermission(1001)
            }
            SectionSpacer()
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                Text("How to start Shizuku", color = Palette.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "1. Install the Shizuku app from the Play Store.\n" +
                        "2. Open Shizuku and tap 'Start via Wireless debugging'.\n" +
                        "3. Follow its pairing steps on this phone. No computer is needed.\n" +
                        "4. Come back here and allow permission.\n\n" +
                        "After the phone restarts, Shizuku must be started again. This screen will tell you.",
                    color = Palette.TextSecondary, fontSize = 14.sp
                )
            }
        }
    }
}
