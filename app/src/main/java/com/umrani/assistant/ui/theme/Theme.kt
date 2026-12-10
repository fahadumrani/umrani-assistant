package com.umrani.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Fahad's final palette (2026-12-10): WHITE light theme, teal + orange
// accents only. No deep blue, no pink/purple/violet/magenta anywhere.
object Palette {
    val Background = Color(0xFFFFFFFF)
    val Card = Color(0xFFF4F4F6)
    val CardBorder = Color(0xFFE3E3E8)
    val TextPrimary = Color(0xFF111111)
    val TextSecondary = Color(0xFF5A5A5E)
    val Teal = Color(0xFF0FB5A8)
    val Orange = Color(0xFFFF7A1A)
    val Green = Color(0xFF16A34A)
    val Red = Color(0xFFEF4444)
    // Legacy names kept so components compile; mapped to teal/orange only.
    val Cyan = Teal
    val IceBlue = Teal
    val Violet = Orange
    val Pink = Orange
    val Magenta = Teal
    val Gold = Orange
}

private val LightScheme = lightColorScheme(
    primary = Palette.Teal,
    onPrimary = Color.White,
    secondary = Palette.Orange,
    onSecondary = Color.White,
    tertiary = Palette.Orange,
    onTertiary = Color.White,
    background = Palette.Background,
    onBackground = Palette.TextPrimary,
    surface = Palette.Card,
    onSurface = Palette.TextPrimary,
    surfaceVariant = Palette.CardBorder,
    onSurfaceVariant = Palette.TextSecondary,
    error = Palette.Red
)

@Composable
fun UmraniTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightScheme,
        typography = Typography(),
        content = content
    )
}
