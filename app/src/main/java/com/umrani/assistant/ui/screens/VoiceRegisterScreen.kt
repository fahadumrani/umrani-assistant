package com.umrani.assistant.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.umrani.assistant.core.AssistantSession
import com.umrani.assistant.core.Prefs
import com.umrani.assistant.ui.components.GlassCard
import com.umrani.assistant.ui.components.PrimaryButton
import com.umrani.assistant.ui.components.ScreenTitle
import com.umrani.assistant.ui.components.SectionSpacer
import com.umrani.assistant.ui.components.SoundWave
import com.umrani.assistant.ui.theme.Palette

@Composable
fun VoiceRegisterScreen(nav: NavController) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    val enrolled = Prefs.voiceprint.isNotBlank()
    Column(
        Modifier.fillMaxSize().background(Palette.Background).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ScreenTitle("Voice Unlock") { nav.popBackStack() }
        Spacer(Modifier.height(12.dp))
        SoundWave(amplitude = 0.4f, active = step in 1..3, modifier = Modifier.fillMaxWidth().height(110.dp))
        SectionSpacer()
        Text(
            if (enrolled) "Your voice is registered." else "Teach the assistant your voice.",
            color = Palette.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Say the phrase three times. Only your voice will unlock the phone. " +
                "Your voiceprint stays on this phone and never leaves it.",
            color = Palette.TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center
        )
        SectionSpacer()
        GlassCard(Modifier.fillMaxWidth()) {
            Text(
                "\u201CHey Umrani, unlock my phone\u201D",
                color = Palette.TextPrimary, fontSize = 18.sp,
                fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        SectionSpacer()
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) { i ->
                Box(
                    Modifier.size(14.dp).clip(CircleShape)
                        .background(if (i < step) Palette.Teal else Palette.CardBorder)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            when {
                step == 0 -> "Ready when you are"
                step in 1..2 -> "Good. ${3 - step} more time(s)"
                else -> "Done"
            },
            color = Palette.TextSecondary, fontSize = 14.sp
        )
        SectionSpacer()
        PrimaryButton(
            text = if (step >= 3) "Registered" else "Start recording",
            modifier = Modifier.fillMaxWidth()
        ) {
            if (step < 3) {
                step++
                AssistantSession.speak(context, "Please say the phrase.")
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Voice unlock can be fooled by a recording of your voice. " +
                "After 3 wrong tries it switches off until you unlock with fingerprint or PIN.",
            color = Palette.Orange, fontSize = 13.sp, textAlign = TextAlign.Center
        )
    }
}
