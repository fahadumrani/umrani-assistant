package com.umrani.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.umrani.assistant.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.sin

/**
 * Siri-style colourful sound wave, drawn in code. Bars react to [amplitude]
 * (0..1) and keep a gentle idle motion. Colours run teal -> green -> orange.
 * No deep blue anywhere.
 */
@Composable
fun SoundWave(
    amplitude: Float,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 900 else 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val colors = listOf(
        Palette.Teal, Color(0xFF10B981), Palette.Green,
        Color(0xFF84CC16), Palette.Orange, Color(0xFFFF9A3D)
    )
    Canvas(modifier = modifier) {
        val bars = 28
        val gap = size.width / bars
        val barWidth = gap * 0.45f
        val centerY = size.height / 2f
        val base = if (active) 0.18f + amplitude * 0.82f else 0.10f
        for (i in 0 until bars) {
            val t = i.toFloat() / (bars - 1)
            val envelope = sin(t * PI).toFloat() // taller in the middle
            val wave = 0.55f + 0.45f * sin(phase + t * 6.0f)
            val h = size.height * base * envelope * wave
            val x = gap * i + (gap - barWidth) / 2f
            val color = colors[(t * (colors.size - 1)).toInt().coerceIn(0, colors.size - 1)]
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.55f), color, color.copy(alpha = 0.55f)),
                    startY = centerY - h / 2f,
                    endY = centerY + h / 2f
                ),
                topLeft = Offset(x, centerY - h / 2f),
                size = Size(barWidth, h.coerceAtLeast(6f)),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
