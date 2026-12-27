package com.lexipulse.vocab.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.lexipulse.vocab.domain.ThemeMode

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = AmberSecondary,
    onSecondary = Color.White,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = OnAmberContainerLight,
    tertiary = CobaltTertiary,
    onTertiary = Color.White,
    tertiaryContainer = CobaltContainerLight,
    onTertiaryContainer = OnCobaltContainerLight,
    background = PaperBackground,
    onBackground = InkPrimary,
    surface = PaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = PaperOutline,
    error = WrongCoral,
    errorContainer = WrongCoralBg
)

private val DarkColors = darkColorScheme(
    primary = EmeraldDarkPrimary,
    onPrimary = Color(0xFF06251C),
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = Color(0xFFB7F4DF),
    secondary = AmberDarkSecondary,
    onSecondary = Color(0xFF2B1900),
    secondaryContainer = AmberDarkContainer,
    onSecondaryContainer = Color(0xFFFFE5AE),
    tertiary = CobaltDarkTertiary,
    onTertiary = Color(0xFF082147),
    tertiaryContainer = CobaltDarkContainer,
    onTertiaryContainer = Color(0xFFD6E8FF),
    background = ForestBackground,
    onBackground = ForestInkPrimary,
    surface = ForestSurface,
    onSurface = ForestInkPrimary,
    surfaceVariant = ForestSurfaceVariant,
    onSurfaceVariant = ForestInkSecondary,
    outline = ForestOutline,
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF531818)
)

@Composable
fun LexiPulseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = LexiTypography,
        content = content
    )
}
