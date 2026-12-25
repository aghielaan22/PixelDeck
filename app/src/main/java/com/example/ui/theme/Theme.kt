package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PixelDeckDarkColorScheme = darkColorScheme(
    primary = ArcadeMint,
    onPrimary = ConsoleWell,
    primaryContainer = ArcadeMintContainer,
    onPrimaryContainer = ArcadeMint,
    secondary = SynthCoral,
    onSecondary = ConsoleWell,
    secondaryContainer = SynthCoralContainer,
    onSecondaryContainer = SynthCoral,
    tertiary = StampGold,
    onTertiary = ConsoleWell,
    tertiaryContainer = StampGoldContainer,
    onTertiaryContainer = StampGold,
    background = ConsoleChassis,
    onBackground = InkPrimary,
    surface = ConsoleSurface,
    onSurface = InkPrimary,
    surfaceVariant = ConsoleSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ConsoleWell,
    surfaceContainerLow = ConsoleChassis,
    surfaceContainer = ConsoleSurface,
    surfaceContainerHigh = ConsoleSurfaceElevated,
    surfaceContainerHighest = ConsoleSurfaceHigh,
    outline = ConsoleBezel,
    outlineVariant = ConsoleBezelBright,
    error = StatusError,
    onError = ConsoleWell,
    errorContainer = StatusErrorContainer,
    onErrorContainer = StatusError
)

val PixelDeckShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun PixelDeckTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PixelDeckDarkColorScheme,
        typography = PixelDeckTypography,
        shapes = PixelDeckShapes,
        content = content
    )
}
