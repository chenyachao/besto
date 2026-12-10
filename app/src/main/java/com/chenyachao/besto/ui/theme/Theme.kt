package com.chenyachao.besto.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** 番茄红 + 香菜绿的家常配色 */
private val LightColors = lightColorScheme(
    primary = Color(0xFFB23A2A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD3),
    onPrimaryContainer = Color(0xFF3F0B03),
    secondary = Color(0xFF5B6B4F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFEACB),
    onSecondaryContainer = Color(0xFF1A2A12),
    background = Color(0xFFFFF8F5),
    onBackground = Color(0xFF241912),
    surface = Color(0xFFFFFBF9),
    onSurface = Color(0xFF241912),
    surfaceVariant = Color(0xFFF4E0D6),
    onSurfaceVariant = Color(0xFF53433C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF3ED),
    surfaceContainer = Color(0xFFFFECE4),
    surfaceContainerHigh = Color(0xFFFBE3D8),
    surfaceContainerHighest = Color(0xFFF5D9CD),
    surfaceDim = Color(0xFFE9D6CD),
    surfaceBright = Color(0xFFFFFBF9),
    outline = Color(0xFF8A7268),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB4A5),
    onPrimary = Color(0xFF5F140A),
    primaryContainer = Color(0xFF8C2B1B),
    onPrimaryContainer = Color(0xFFFFDAD3),
    secondary = Color(0xFFC3CEAF),
    onSecondary = Color(0xFF2C3A22),
    secondaryContainer = Color(0xFF425437),
    onSecondaryContainer = Color(0xFFDFEACB),
    background = Color(0xFF1A110D),
    onBackground = Color(0xFFF1DFD7),
    surface = Color(0xFF231A16),
    onSurface = Color(0xFFF1DFD7),
    surfaceVariant = Color(0xFF53433C),
    onSurfaceVariant = Color(0xFFD8C2B8),
    surfaceContainerLowest = Color(0xFF140C08),
    surfaceContainerLow = Color(0xFF231A16),
    surfaceContainer = Color(0xFF281E19),
    surfaceContainerHigh = Color(0xFF332823),
    surfaceContainerHighest = Color(0xFF3E322C),
    surfaceDim = Color(0xFF1A110D),
    surfaceBright = Color(0xFF42352F),
    outline = Color(0xFFA08C83),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun BestoTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = Typography(),
        content = content
    )
}
