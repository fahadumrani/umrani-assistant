package com.umrani.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.umrani.assistant.core.Prefs
import com.umrani.assistant.ui.components.PrimaryButton
import com.umrani.assistant.ui.components.ScreenTitle
import com.umrani.assistant.ui.components.SectionSpacer
import com.umrani.assistant.ui.theme.Palette

@Composable
fun PinSetupScreen(nav: NavController) {
    var pin by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Palette.Background).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ScreenTitle("Unlock PIN") { nav.popBackStack() }
        Spacer(Modifier.height(10.dp))
        Text(
            "Enter the same PIN you use to unlock this phone. " +
                "After your voice is recognised, the assistant types it for you.",
            color = Palette.TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center
        )
        SectionSpacer()
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(6) { i ->
                Box(
                    Modifier.size(16.dp).clip(CircleShape)
                        .background(if (i < pin.length) Palette.Teal else Palette.Background)
                        .border(2.dp, if (i < pin.length) Palette.Teal else Palette.CardBorder, CircleShape)
                )
            }
        }
        SectionSpacer()
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫"))
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier.size(72.dp).clip(CircleShape)
                            .background(if (key.isEmpty()) Palette.Background else Palette.Card)
                            .clickable(enabled = key.isNotEmpty()) {
                                saved = false
                                pin = when {
                                    key == "⌫" -> pin.dropLast(1)
                                    pin.length < 6 -> pin + key
                                    else -> pin
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(key, color = Palette.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        PrimaryButton(if (saved) "Saved" else "Save PIN") {
            if (pin.length >= 4) {
                Prefs.unlockPin = pin
                saved = true
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Stored encrypted on this phone only.",
            color = Palette.TextSecondary, fontSize = 13.sp
        )
    }
}
