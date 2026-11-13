package com.ifce.adveditor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    background = PlayerBackground,
    onBackground = Graphite,
    surface = Color.White,
    onSurface = Graphite,
    surfaceVariant = NeutralPanel,
    onSurfaceVariant = Slate,
    surfaceContainerHigh = Color.White,
    primary = PlayerBlue,
    onPrimary = Color.White,
    secondary = PlayerBlueDark,
    secondaryContainer = PlayerBlueLight,
    onSecondaryContainer = Graphite,
    outline = Color(0xFF6B7280),
    outlineVariant = Silver,
    surfaceTint = PlayerBlue,
)

private val DarkColors = darkColorScheme(
    background = Graphite,
    onBackground = Color.White,
    surface = DarkPanel,
    onSurface = Color.White,
    surfaceVariant = DarkNeutralPanel,
    onSurfaceVariant = Silver,
    surfaceContainerHigh = DarkPanel,
    primary = PlayerBlueLight,
    onPrimary = Graphite,
    secondary = PlayerBlueLight,
    secondaryContainer = PlayerBlueDark,
    onSecondaryContainer = Color.White,
    outline = Color(0xFF9CA3AF),
    outlineVariant = Slate,
    surfaceTint = PlayerBlueLight,
)

@Composable
fun ADVEditorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
