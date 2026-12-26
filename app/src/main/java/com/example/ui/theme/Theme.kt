package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val WildToonLightColorScheme = lightColorScheme(
    primary = CanopyEmerald,
    onPrimary = OnCanopyEmerald,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = MarigoldAmber,
    onSecondary = OnMarigoldAmber,
    secondaryContainer = ButterContainer,
    onSecondaryContainer = OnButterContainer,
    tertiary = CoralPop,
    onTertiary = OnCoralPop,
    tertiaryContainer = PeachContainer,
    onTertiaryContainer = OnPeachContainer,
    background = WarmCream,
    onBackground = ForestInk,
    surface = WarmCream,
    onSurface = ForestInk,
    surfaceVariant = SurfaceSage,
    onSurfaceVariant = MutedMoss,
    surfaceContainerLowest = SurfaceCardLight,
    surfaceContainerLow = SurfaceWarm,
    surfaceContainer = SurfaceSage,
    surfaceContainerHigh = SurfaceSand,
    surfaceContainerHighest = OutlineSoft,
    outline = OutlineSage,
    outlineVariant = OutlineSoft,
    error = ErrorRed,
    errorContainer = ErrorContainerLight,
)

private val WildToonDarkColorScheme = darkColorScheme(
    primary = NightEmerald,
    onPrimary = OnNightEmerald,
    primaryContainer = NightEmeraldContainer,
    onPrimaryContainer = OnNightEmeraldContainer,
    secondary = NightGold,
    onSecondary = OnNightGold,
    secondaryContainer = NightGoldContainer,
    onSecondaryContainer = OnNightGoldContainer,
    tertiary = NightCoral,
    onTertiary = OnNightCoral,
    tertiaryContainer = NightCoralContainer,
    onTertiaryContainer = OnNightCoralContainer,
    background = NightCanvas,
    onBackground = NightInk,
    surface = NightCanvas,
    onSurface = NightInk,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = NightMuted,
    surfaceContainerLowest = NightCanvas,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurfaceHigh,
    surfaceContainerHigh = NightSurfaceHighest,
    surfaceContainerHighest = NightOutline,
    outline = NightOutline,
    outlineVariant = NightSurfaceHigh,
)

private val WildToonShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun WildToonTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) WildToonDarkColorScheme else WildToonLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = WildToonShapes,
        content = content,
    )
}
