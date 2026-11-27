package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = NileEmerald,
    onPrimary = Color.White,
    primaryContainer = NileEmeraldContainer,
    onPrimaryContainer = OnNileEmeraldContainer,
    secondary = ChampagneGold,
    onSecondary = Color.White,
    secondaryContainer = ChampagneGoldContainer,
    onSecondaryContainer = OnChampagneGoldContainer,
    tertiary = SlateIndigo,
    onTertiary = Color.White,
    tertiaryContainer = SlateIndigoContainer,
    onTertiaryContainer = OnSlateIndigoContainer,
    background = AlabasterBackground,
    onBackground = InkDark,
    surface = AlabasterSurface,
    onSurface = InkDark,
    surfaceVariant = AlabasterSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = AlabasterOutline,
    outlineVariant = AlabasterOutline.copy(alpha = 0.55f),
    error = ExpenseTerracotta,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = NileEmeraldBright,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0E3E2E),
    onPrimaryContainer = Color(0xFFBDEBD7),
    secondary = ChampagneGold,
    onSecondary = Color(0xFF1F1602),
    secondaryContainer = Color(0xFF423209),
    onSecondaryContainer = Color(0xFFF6E7C1),
    tertiary = Color(0xFF7CB4D4),
    onTertiary = Color(0xFF0A2433),
    tertiaryContainer = Color(0xFF173A4F),
    onTertiaryContainer = Color(0xFFD6E9F5),
    background = ObsidianBackground,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = InkLightMuted,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline.copy(alpha = 0.6f),
    error = ExpenseTerracottaDark,
    onError = Color(0xFF330C07)
)

val MasaryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MasaryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MasaryTypography,
        shapes = MasaryShapes,
        content = content
    )
}
