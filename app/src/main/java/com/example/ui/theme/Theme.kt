package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    secondary = NeonPurple,
    tertiary = TextPrimary,
    background = SpaceBlack,
    surface = DeepIndigo,
    onPrimary = SpaceBlack,
    onSecondary = SpaceBlack,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    error = RedAccent
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
