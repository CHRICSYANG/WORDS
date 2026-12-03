package com.vocabtrainer.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF3B5BA5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE5FA),
    onPrimaryContainer = Color(0xFF11284F),
    secondary = Color(0xFF4F7A5B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDEDDF),
    onSecondaryContainer = Color(0xFF12291A),
    tertiary = Color(0xFF7A5B2F),
    tertiaryContainer = Color(0xFFF6E7C8),
    onTertiaryContainer = Color(0xFF2C1E06),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF1A1C1E),
    surface = Color.White,
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFECEFF4),
    onSurfaceVariant = Color(0xFF4A5568),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFFC3C9D4)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAFC6FF),
    onPrimary = Color(0xFF0A234B),
    primaryContainer = Color(0xFF24406F),
    onPrimaryContainer = Color(0xFFD9E2FF),
    secondary = Color(0xFFB6D3BC),
    onSecondary = Color(0xFF1E3A25),
    secondaryContainer = Color(0xFF35533C),
    onSecondaryContainer = Color(0xFFD2EED7),
    tertiary = Color(0xFFE6C68C),
    tertiaryContainer = Color(0xFF4A3A1C),
    onTertiaryContainer = Color(0xFFF6E7C8),
    background = Color(0xFF101317),
    onBackground = Color(0xFFE2E5EA),
    surface = Color(0xFF171B21),
    onSurface = Color(0xFFE2E5EA),
    surfaceVariant = Color(0xFF272D36),
    onSurfaceVariant = Color(0xFFB8C0CC),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF5C1A16),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF4B5360)
)

@Composable
fun VocabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> runCatching {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }.getOrElse {
            if (darkTheme) DarkColors else LightColors
        }

        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}
