package com.umrani.assistant.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.umrani.assistant.core.Prefs
import com.umrani.assistant.core.WakeWordService
import com.umrani.assistant.ui.Routes
import com.umrani.assistant.ui.components.GlassCard
import com.umrani.assistant.ui.components.ScreenTitle
import com.umrani.assistant.ui.components.SectionSpacer
import com.umrani.assistant.ui.components.SettingNavRow
import com.umrani.assistant.ui.components.SettingToggleRow
import com.umrani.assistant.ui.theme.Palette

@Composable
fun SettingsScreen(nav: NavController) {
    val context = LocalContext.current
    var wake by remember { mutableStateOf(Prefs.wakeWordEnabled) }
    val wakePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) WakeWordService.startIfEnabled(context)
        else {
            wake = false
            Prefs.wakeWordEnabled = false
        }
    }
    var lock by remember { mutableStateOf(Prefs.lockScreenEnabled) }
    var battery by remember { mutableStateOf(Prefs.batterySaverEnabled) }
    var voice by remember { mutableStateOf(Prefs.voiceName) }
    var language by remember { mutableStateOf(Prefs.language) }

    Column(
        Modifier.fillMaxSize().background(Palette.Background)
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
    ) {
        ScreenTitle("Settings") { nav.popBackStack() }
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                SettingToggleRow(
                    "Wake word",
                    "Say 'Hey Umrani' to open the assistant",
                    wake
                ) {
                    wake = it
                    Prefs.wakeWordEnabled = it
                    if (it) {
                        if (ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                        ) WakeWordService.startIfEnabled(context)
                        else wakePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        WakeWordService.stop(context)
                    }
                }
                SettingToggleRow(
                    "Lock screen assistant",
                    "Use the assistant without unlocking",
                    lock
                ) { lock = it; Prefs.lockScreenEnabled = it }
                SettingToggleRow(
                    "Battery saver",
                    "Stop listening when battery is low",
                    battery
                ) { battery = it; Prefs.batterySaverEnabled = it }
            }
        }
        SectionSpacer()
        Text("Voice", color = Palette.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ChipRow(
            options = listOf("Kore", "Puck", "Charon", "Aoede", "Fenrir", "Leda", "Orus", "Zephyr"),
            selected = voice
        ) { voice = it; Prefs.voiceName = it }
        SectionSpacer()
        Text("Language", color = Palette.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ChipRow(
            options = listOf("auto", "en", "ur", "sd", "ps", "pa"),
            selected = language,
            labels = mapOf(
                "auto" to "Auto", "en" to "English", "ur" to "Urdu",
                "sd" to "Sindhi", "ps" to "Pashto", "pa" to "Punjabi"
            )
        ) { language = it; Prefs.language = it }
        SectionSpacer()
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                SettingNavRow("Gemini API key", if (Prefs.apiKey.isBlank()) "Not added yet" else "Saved on this phone") {
                    nav.navigate(Routes.API_KEY)
                }
                SettingNavRow("Voice unlock", "Register your voice for unlocking") {
                    nav.navigate(Routes.VOICE_REGISTER)
                }
                SettingNavRow("Unlock PIN", if (Prefs.unlockPin.isBlank()) "Not set" else "Saved (encrypted)") {
                    nav.navigate(Routes.PIN_SETUP)
                }
                SettingNavRow("Shizuku", "No-touch Wi-Fi and Bluetooth control") {
                    nav.navigate(Routes.SHIZUKU)
                }
                SettingNavRow("Permissions", "Check what the assistant can use") {
                    nav.navigate(Routes.PERMISSIONS)
                }
                SettingNavRow("SOS", "Emergency contacts and location") {
                    nav.navigate(Routes.SOS)
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun ChipRow(
    options: List<String>,
    selected: String,
    labels: Map<String, String> = emptyMap(),
    onSelect: (String) -> Unit
) {
    Column {
        options.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                row.forEach { option ->
                    val isSelected = option == selected
                    Text(
                        text = labels[option] ?: option,
                        color = if (isSelected) Color.White else Palette.TextPrimary,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (isSelected) Palette.Teal else Palette.Card)
                            .clickable { onSelect(option) }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}
