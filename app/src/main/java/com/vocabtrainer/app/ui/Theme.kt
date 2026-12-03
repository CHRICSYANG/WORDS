package com.vocabtrainer.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F5DA8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6F5),
    onPrimaryContainer = Color(0xFF12294A),
    secondary = Color(0xFF4F7A5B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDEDDF),
    onSecondaryContainer = Color(0xFF12291A),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF1A1C1E),
    surface = Color.White,
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFECEFF4),
    onSurfaceVariant = Color(0xFF4A5568),
    error = Color(0xFFB3261E),
    outline = Color(0xFFC3C9D4)
)

@Composable
fun VocabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = Typography(),
        content = content
    )
}
