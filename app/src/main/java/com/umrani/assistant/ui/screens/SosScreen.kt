package com.umrani.assistant.ui.screens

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.umrani.assistant.core.AssistantSession
import com.umrani.assistant.core.Prefs
import com.umrani.assistant.sos.SosManager
import com.umrani.assistant.ui.components.GlassCard
import com.umrani.assistant.ui.components.PrimaryButton
import com.umrani.assistant.ui.components.ScreenTitle
import com.umrani.assistant.ui.components.SectionSpacer
import com.umrani.assistant.ui.components.SettingToggleRow
import com.umrani.assistant.ui.theme.Palette

@Composable
fun SosScreen(nav: NavController) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf(Prefs.emergencyContacts) }
    var sendLocation by remember { mutableStateOf(Prefs.sosSendLocation) }
    var saved by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().background(Palette.Background).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ScreenTitle("SOS") { nav.popBackStack() }
        Text(
            "Say \u201Cmadad\u201D or press the button and your emergency contacts " +
                "get an SMS with your location. SOS works in any voice, " +
                "so anyone can call for help for you.",
            color = Palette.TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center
        )
        SectionSpacer()
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                OutlinedTextField(
                    value = contacts,
                    onValueChange = { contacts = it; saved = false },
                    label = { Text("Emergency contacts") },
                    placeholder = { Text("Abu|03001234567; Bhai|03211234567") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Format: Name|number, separated by semicolons.",
                    color = Palette.TextSecondary, fontSize = 12.sp
                )
                SettingToggleRow(
                    "Send my location",
                    "Attach a Google Maps link to the SOS SMS",
                    sendLocation
                ) { sendLocation = it; Prefs.sosSendLocation = it }
                PrimaryButton(if (saved) "Saved" else "Save contacts", Modifier.fillMaxWidth()) {
                    Prefs.emergencyContacts = contacts
                    saved = true
                }
            }
        }
        SectionSpacer()
        Box(
            Modifier.size(120.dp).clip(CircleShape).background(Palette.Red)
                .clickable {
                    Prefs.emergencyContacts = contacts
                    result = SosManager.trigger(context)
                    AssistantSession.speak(context, result)
                },
            contentAlignment = Alignment.Center
        ) {
            Text("SOS", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
        if (result.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(result, color = Palette.TextPrimary, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}
