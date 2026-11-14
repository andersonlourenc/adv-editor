package com.ifce.adveditor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = AdvBlue,
    secondary = AdvBlueDark,
    tertiary = AdvBlueLight,
    background = AdvBackground,
    surface = AdvSurface,
    onPrimary = AdvSurface,
    onSecondary = AdvSurface,
    onTertiary = AdvTextPrimary,
    onBackground = AdvTextPrimary,
    onSurface = AdvTextPrimary,
    primaryContainer = AdvBlueLight,
    onPrimaryContainer = AdvTextPrimary,
    secondaryContainer = AdvBlueLight,
    onSecondaryContainer = AdvTextPrimary,
    surfaceVariant = AdvBlueLight,
    onSurfaceVariant = AdvTextSecondary,
    surfaceContainerLow = AdvSurface,
    surfaceContainer = AdvBackground,
    surfaceContainerHigh = AdvBlueLight,
    outline = AdvTextSecondary,
    outlineVariant = Color(0xFFB8D5FA),
    surfaceTint = AdvBlue,
)

private val DarkColors = darkColorScheme(
    primary = AdvBlueLight,
    secondary = AdvBlue,
    tertiary = AdvBlueDark,
    background = AdvTextPrimary,
    surface = AdvTextPrimary,
    onPrimary = AdvTextPrimary,
    onSecondary = AdvSurface,
    onTertiary = AdvSurface,
    onBackground = AdvSurface,
    onSurface = AdvSurface,
    primaryContainer = AdvBlueDark,
    onPrimaryContainer = AdvSurface,
    secondaryContainer = AdvBlueDark,
    onSecondaryContainer = AdvSurface,
    surfaceVariant = Color(0xFF1F2937),
    onSurfaceVariant = Color(0xFFD1D5DB),
    surfaceContainerLow = AdvTextPrimary,
    surfaceContainer = Color(0xFF1F2937),
    surfaceContainerHigh = Color(0xFF374151),
    outline = Color(0xFF9CA3AF),
    outlineVariant = Color(0xFF4B5563),
    surfaceTint = AdvBlueLight,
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
