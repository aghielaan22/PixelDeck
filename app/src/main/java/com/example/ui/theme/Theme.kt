package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AppAccentChoice
import com.example.data.prefs.AppCornerStyle
import com.example.data.prefs.AppThemePreset
import com.example.data.prefs.StudioSettings

@Immutable
data class StudioPalette(
    val chassis: Color,
    val well: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHigh: Color,
    val bezel: Color,
    val bezelBright: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val beatsAccent: Color,
    val coralAccent: Color,
    val mosaicAccent: Color,
    val voxelAccent: Color,
    val error: Color,
    val errorContainer: Color,
    val isDark: Boolean
)

val LocalStudioPalette = staticCompositionLocalOf {
    paletteFor(AppThemePreset.OBSIDIAN, AppAccentChoice.AUTO)
}

val LocalHapticsEnabled = staticCompositionLocalOf { true }

fun paletteFor(preset: AppThemePreset, accent: AppAccentChoice): StudioPalette {
    val override = accent.hex?.let { Color(android.graphics.Color.parseColor(it)) }
    val base = when (preset) {
        AppThemePreset.OBSIDIAN -> StudioPalette(
            chassis = Color(0xFF0C0F14),
            well = Color(0xFF07090D),
            surface = Color(0xFF141922),
            surfaceElevated = Color(0xFF1B2230),
            surfaceHigh = Color(0xFF232C3D),
            bezel = Color(0xFF273143),
            bezelBright = Color(0xFF3A4760),
            inkPrimary = Color(0xFFF3F6FA),
            inkSecondary = Color(0xFFB5C0D1),
            inkMuted = Color(0xFF7E8B9F),
            beatsAccent = Color(0xFF35F2B8),
            coralAccent = Color(0xFFFF6B57),
            mosaicAccent = Color(0xFFF5C451),
            voxelAccent = Color(0xFF5B9DFF),
            error = Color(0xFFFF5566),
            errorContainer = Color(0xFF42141B),
            isDark = true
        )
        AppThemePreset.WARM_PAPER -> StudioPalette(
            chassis = Color(0xFFF3EFE6),
            well = Color(0xFFE7E1D5),
            surface = Color(0xFFFBF8F2),
            surfaceElevated = Color(0xFFEDE7DB),
            surfaceHigh = Color(0xFFE2DACB),
            bezel = Color(0xFFD5CCB9),
            bezelBright = Color(0xFFB9AF9B),
            inkPrimary = Color(0xFF1B1E24),
            inkSecondary = Color(0xFF4A505C),
            inkMuted = Color(0xFF757B87),
            beatsAccent = Color(0xFF0E9F72),
            coralAccent = Color(0xFFD94A38),
            mosaicAccent = Color(0xFFC98A12),
            voxelAccent = Color(0xFF2B67C9),
            error = Color(0xFFBA1A1A),
            errorContainer = Color(0xFFFFDAD6),
            isDark = false
        )
        AppThemePreset.MIDNIGHT_NEON -> StudioPalette(
            chassis = Color(0xFF090817),
            well = Color(0xFF05040E),
            surface = Color(0xFF121028),
            surfaceElevated = Color(0xFF1B1739),
            surfaceHigh = Color(0xFF26204F),
            bezel = Color(0xFF2F285E),
            bezelBright = Color(0xFF493E8A),
            inkPrimary = Color(0xFFF4F1FF),
            inkSecondary = Color(0xFFC1B8E6),
            inkMuted = Color(0xFF8A80B8),
            beatsAccent = Color(0xFF22F5D6),
            coralAccent = Color(0xFFFF57A8),
            mosaicAccent = Color(0xFFFFC845),
            voxelAccent = Color(0xFF6B8AFF),
            error = Color(0xFFFF4D6D),
            errorContainer = Color(0xFF491124),
            isDark = true
        )
        AppThemePreset.MONO_SLATE -> StudioPalette(
            chassis = Color(0xFF111214),
            well = Color(0xFF0A0B0D),
            surface = Color(0xFF191B1F),
            surfaceElevated = Color(0xFF22252B),
            surfaceHigh = Color(0xFF2C3037),
            bezel = Color(0xFF333840),
            bezelBright = Color(0xFF4C535E),
            inkPrimary = Color(0xFFF5F6F7),
            inkSecondary = Color(0xFFBFC4CC),
            inkMuted = Color(0xFF828894),
            beatsAccent = Color(0xFFD2F55C),
            coralAccent = Color(0xFFFF7A59),
            mosaicAccent = Color(0xFFE5E7EB),
            voxelAccent = Color(0xFF8FB8FF),
            error = Color(0xFFFF5B5B),
            errorContainer = Color(0xFF3F1616),
            isDark = true
        )
    }
    return if (override != null) {
        base.copy(
            beatsAccent = override,
            mosaicAccent = override,
            voxelAccent = override
        )
    } else {
        base
    }
}

private fun buildColorScheme(p: StudioPalette): ColorScheme {
    val onAccent = if (p.isDark) Color(0xFF090B0E) else Color.White
    return if (p.isDark) {
        darkColorScheme(
            primary = p.beatsAccent,
            onPrimary = onAccent,
            primaryContainer = p.beatsAccent.copy(alpha = 0.18f),
            onPrimaryContainer = p.beatsAccent,
            secondary = p.coralAccent,
            onSecondary = onAccent,
            secondaryContainer = p.coralAccent.copy(alpha = 0.18f),
            onSecondaryContainer = p.coralAccent,
            tertiary = p.mosaicAccent,
            onTertiary = onAccent,
            tertiaryContainer = p.mosaicAccent.copy(alpha = 0.18f),
            onTertiaryContainer = p.mosaicAccent,
            background = p.chassis,
            onBackground = p.inkPrimary,
            surface = p.surface,
            onSurface = p.inkPrimary,
            surfaceVariant = p.surfaceElevated,
            onSurfaceVariant = p.inkSecondary,
            surfaceContainerLowest = p.well,
            surfaceContainerLow = p.chassis,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surfaceElevated,
            surfaceContainerHighest = p.surfaceHigh,
            outline = p.bezel,
            outlineVariant = p.bezelBright,
            error = p.error,
            onError = Color.White,
            errorContainer = p.errorContainer,
            onErrorContainer = if (p.isDark) p.error else Color(0xFF410002)
        )
    } else {
        lightColorScheme(
            primary = p.beatsAccent,
            onPrimary = Color.White,
            primaryContainer = p.beatsAccent.copy(alpha = 0.14f),
            onPrimaryContainer = p.beatsAccent,
            secondary = p.coralAccent,
            onSecondary = Color.White,
            secondaryContainer = p.coralAccent.copy(alpha = 0.14f),
            onSecondaryContainer = p.coralAccent,
            tertiary = p.mosaicAccent,
            onTertiary = Color.White,
            tertiaryContainer = p.mosaicAccent.copy(alpha = 0.14f),
            onTertiaryContainer = p.mosaicAccent,
            background = p.chassis,
            onBackground = p.inkPrimary,
            surface = p.surface,
            onSurface = p.inkPrimary,
            surfaceVariant = p.surfaceElevated,
            onSurfaceVariant = p.inkSecondary,
            surfaceContainerLowest = p.well,
            surfaceContainerLow = p.chassis,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surfaceElevated,
            surfaceContainerHighest = p.surfaceHigh,
            outline = p.bezel,
            outlineVariant = p.bezelBright,
            error = p.error,
            onError = Color.White,
            errorContainer = p.errorContainer,
            onErrorContainer = Color(0xFF410002)
        )
    }
}

fun buildShapes(style: AppCornerStyle): Shapes {
    val s = style.scale
    return Shapes(
        extraSmall = RoundedCornerShape((6f * s).dp),
        small = RoundedCornerShape((10f * s).dp),
        medium = RoundedCornerShape((16f * s).dp),
        large = RoundedCornerShape((22f * s).dp),
        extraLarge = RoundedCornerShape((28f * s).dp)
    )
}

object PixelDeckTheme {
    val palette: StudioPalette
        @Composable get() = LocalStudioPalette.current
}

@Composable
fun PixelDeckTheme(
    settings: StudioSettings = StudioSettings(),
    content: @Composable () -> Unit
) {
    val palette = paletteFor(settings.themePreset, settings.accentChoice)
    val glassConfig = LiquidGlassConfig(
        enabled = settings.liquidGlassEnabled,
        intensity = settings.glassIntensity,
        specularStrength = settings.glassSpecularStrength,
        animationSpeed = settings.glassAnimationSpeed,
        tintStrength = settings.glassTintStrength,
        rimWidth = settings.glassRimWidth,
        refractionGlow = settings.glassRefractionGlow
    )
    CompositionLocalProvider(
        LocalStudioPalette provides palette,
        LocalHapticsEnabled provides settings.hapticsEnabled,
        LocalLiquidGlass provides glassConfig
    ) {
        MaterialTheme(
            colorScheme = buildColorScheme(palette),
            typography = PixelDeckTypography,
            shapes = buildShapes(settings.cornerStyle),
            content = content
        )
    }
}
