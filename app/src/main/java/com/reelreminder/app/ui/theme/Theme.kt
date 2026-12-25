package com.reelreminder.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    LIGHT("Light (default)"),
    DARK("Dark"),
    SYSTEM("System")
}

val LocalAppDarkTheme = compositionLocalOf { false }

private val LightSurfaceContainer = Color(0xFFF1F8F7)
private val LightOutlineTeal = Color(0xFFCFE3E1)
private val ScrimTeal40 = Color(0x6604201F)

private val LightColors = lightColorScheme(
    primary = TealDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F5F1),
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = TealPrimary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4F4F2),
    onSecondaryContainer = LightInk,
    tertiary = Color(0xFF0D9488),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF042F2E),
    background = LightB1,
    onBackground = LightInk,
    surface = Color.White,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightMute,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightB1,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainer,
    surfaceContainerHighest = LightB2,
    outline = LightOutlineTeal,
    outlineVariant = LightB2,
    scrim = ScrimTeal40,
    error = Color(0xFFC62828),
    onError = Color.White,
    errorContainer = Color(0xFFFEF3C7),
    onErrorContainer = Color(0xFF78350F),
    inverseSurface = Color.White,
    inverseOnSurface = LightInk,
    inversePrimary = TealDark
)

private val DarkColors = darkColorScheme(
    primary = TealPrimary,
    onPrimary = Color(0xFF04201F),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = TealDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF0A2523),
    onSecondaryContainer = DarkInk,
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF04201F),
    tertiaryContainer = Color(0xFF115E59),
    onTertiaryContainer = DarkInk,
    background = DarkB1,
    onBackground = DarkInk,
    surface = DarkB2,
    onSurface = DarkInk,
    surfaceVariant = Color(0xFF0E2F2D),
    onSurfaceVariant = DarkMute,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = DarkB1,
    surfaceContainerLow = DarkB2,
    surfaceContainer = Color(0xFF0D2B29),
    surfaceContainerHigh = Color(0xFF103432),
    surfaceContainerHighest = Color(0xFF133D3A),
    outline = DarkEdge,
    outlineVariant = Color(0xFF134E4A),
    scrim = ScrimTeal40,
    error = Color(0xFFF87171),
    onError = Color(0xFF04201F),
    errorContainer = Color(0xFF3F2E10),
    onErrorContainer = Color(0xFFFDE68A),
    inverseSurface = DarkB2,
    inverseOnSurface = DarkInk,
    inversePrimary = TealPrimary
)

private val TealSelectionColors = TextSelectionColors(
    handleColor = TealDark,
    backgroundColor = Color(0x4014B8A6)
)

@Composable
fun ReelReminderTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    CompositionLocalProvider(
        LocalAppDarkTheme provides isDark,
        LocalTextSelectionColors provides TealSelectionColors
    ) {
        MaterialTheme(
            colorScheme = if (isDark) DarkColors else LightColors,
            typography = AppTypography,
            content = content
        )
    }
}
