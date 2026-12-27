package com.expertai.mobile.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val RoyalBlue = Color(0xFF4169E1)
val DeepNavy = Color(0xFF05070F)
val NavyCard = Color(0xFF0E1426)

private val ExpertAiColors = darkColorScheme(
    primary = RoyalBlue,
    onPrimary = Color.White,
    background = DeepNavy,
    onBackground = Color.White,
    surface = NavyCard,
    onSurface = Color.White
)

@Composable
fun ExpertAiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ExpertAiColors, content = content)
}
