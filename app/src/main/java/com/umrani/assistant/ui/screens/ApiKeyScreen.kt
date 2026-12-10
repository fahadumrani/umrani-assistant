package com.umrani.assistant.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.umrani.assistant.core.Prefs
import com.umrani.assistant.ui.components.GlassCard
import com.umrani.assistant.ui.components.PrimaryButton
import com.umrani.assistant.ui.components.ScreenTitle
import com.umrani.assistant.ui.components.SectionSpacer
import com.umrani.assistant.ui.theme.Palette

@Composable
fun ApiKeyScreen(nav: NavController) {
    val context = LocalContext.current
    var key by remember { mutableStateOf(Prefs.apiKey) }
    var saved by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Palette.Background).padding(horizontal = 16.dp)
    ) {
        ScreenTitle("Gemini API Key") { nav.popBackStack() }
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                Text(
                    "Your key stays on this phone, encrypted. It is never sent anywhere except Google Gemini.",
                    color = Palette.TextSecondary, fontSize = 14.sp
                )
                SectionSpacer()
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it; saved = false },
                    label = { Text("API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SectionSpacer()
                PrimaryButton(if (saved) "Saved" else "Save key", Modifier.fillMaxWidth()) {
                    Prefs.apiKey = key
                    saved = true
                }
            }
        }
        SectionSpacer()
        Text(
            "Get a free key from Google AI Studio",
            color = Palette.Teal,
            fontSize = 15.sp,
            modifier = Modifier.clickable {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))
                )
            }
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Without a key, phone tasks like calls, alarms, torch and Bluetooth still work offline.",
            color = Palette.TextSecondary, fontSize = 13.sp
        )
    }
}
