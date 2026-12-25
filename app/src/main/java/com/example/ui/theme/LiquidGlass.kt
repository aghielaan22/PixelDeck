package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Immutable
data class LiquidGlassConfig(
    val enabled: Boolean = false,
    val intensity: Float = 0.72f,
    val specularStrength: Float = 0.78f,
    val animationSpeed: Float = 0.70f,
    val tintStrength: Float = 0.48f,
    val rimWidth: Float = 1.25f,
    val refractionGlow: Float = 0.58f
)

val LocalLiquidGlass = staticCompositionLocalOf { LiquidGlassConfig() }

/**
 * Ambient animated fluid-glass backdrop with drifting refractive color orbs.
 * Renders cleanly at 60fps on Canvas with zero third-party deps and works smoothly API 24+.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    forceEnabled: Boolean = false
) {
    val glass = LocalLiquidGlass.current
    val p = PixelDeckTheme.palette
    if (!glass.enabled && !forceEnabled) {
        Box(modifier = modifier.fillMaxSize().background(p.chassis))
        return
    }

    val speed = glass.animationSpeed.coerceIn(0f, 1.5f)
    val durationMs = if (speed <= 0.02f) 120_000 else (18_000f / speed.coerceAtLeast(0.15f)).toInt().coerceIn(5_000, 45_000)
    val transition = rememberInfiniteTransition(label = "liquid_glass_orbs")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "glass_phase"
    )
    val activePhase = if (speed <= 0.02f) 0.8f else phase
    val tint = (if (forceEnabled && glass.tintStrength < 0.25f) 0.55f else glass.tintStrength).coerceIn(0f, 1f)
    val refract = glass.refractionGlow.coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = p.chassis)
        val w = size.width
        val h = size.height
        val baseAlpha = (if (p.isDark) 0.34f else 0.26f) * (0.35f + tint * 0.9f)
        val minDim = max(w, h)

        val orb1Center = Offset(
            x = w * (0.24f + 0.20f * cos(activePhase)),
            y = h * (0.18f + 0.14f * sin(activePhase * 0.85f))
        )
        val orb2Center = Offset(
            x = w * (0.78f + 0.18f * sin(activePhase + 1.4f)),
            y = h * (0.42f + 0.22f * cos(activePhase * 0.7f + 0.8f))
        )
        val orb3Center = Offset(
            x = w * (0.38f + 0.24f * sin(activePhase + 3.1f)),
            y = h * (0.80f + 0.12f * cos(activePhase * 1.1f))
        )
        val orb4Center = Offset(
            x = w * (0.70f + 0.15f * cos(activePhase * 1.3f + 2.2f)),
            y = h * (0.12f + 0.10f * sin(activePhase * 1.2f))
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.beatsAccent.copy(alpha = baseAlpha), Color.Transparent),
                center = orb1Center,
                radius = minDim * 0.52f
            ),
            radius = minDim * 0.52f,
            center = orb1Center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.voxelAccent.copy(alpha = baseAlpha * 0.92f), Color.Transparent),
                center = orb2Center,
                radius = minDim * 0.48f
            ),
            radius = minDim * 0.48f,
            center = orb2Center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.coralAccent.copy(alpha = baseAlpha * 0.85f), Color.Transparent),
                center = orb3Center,
                radius = minDim * 0.46f
            ),
            radius = minDim * 0.46f,
            center = orb3Center
        )
        if (refract > 0.05f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(p.mosaicAccent.copy(alpha = baseAlpha * refract * 0.78f), Color.Transparent),
                    center = orb4Center,
                    radius = minDim * 0.36f
                ),
                radius = minDim * 0.36f,
                center = orb4Center
            )
        }
    }
}

/**
 * Applies a layered refractive liquid-glass fill, diagonal specular rim highlight,
 * and chromatic edge shimmer when Liquid Glass is enabled. Falls back cleanly to a
 * standard surface when disabled.
 */
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(20.dp),
    accent: Color? = null,
    forceGlass: Boolean = false
): Modifier = composed {
    val glass = LocalLiquidGlass.current
    val p = PixelDeckTheme.palette
    val active = glass.enabled || forceGlass
    if (!active) {
        this
            .clip(shape)
            .background(p.surface, shape)
            .border(BorderStroke(1.dp, accent?.copy(alpha = 0.35f) ?: p.bezel), shape)
    } else {
        val frost = (0.16f + (1f - glass.intensity) * 0.56f).coerceIn(0.14f, 0.82f)
        val spec = glass.specularStrength.coerceIn(0f, 1f)
        val tint = glass.tintStrength.coerceIn(0f, 1f)
        val refract = glass.refractionGlow.coerceIn(0f, 1f)
        val rimDp = glass.rimWidth.coerceIn(0.5f, 2.5f).dp
        val tintColor = accent ?: p.beatsAccent

        val baseColor = if (p.isDark) {
            Color(0xFF1A2233).copy(alpha = frost)
        } else {
            Color.White.copy(alpha = (frost + 0.16f).coerceIn(0.32f, 0.86f))
        }

        val rimBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (p.isDark) 0.52f else 0.85f) * spec),
                tintColor.copy(alpha = (0.28f + refract * 0.35f) * (0.4f + tint * 0.6f)),
                Color.White.copy(alpha = (if (p.isDark) 0.14f else 0.38f) * spec),
                p.voxelAccent.copy(alpha = 0.28f * refract)
            ),
            start = Offset.Zero,
            end = Offset(900f, 700f)
        )

        val sheenBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (p.isDark) 0.16f else 0.36f) * spec),
                tintColor.copy(alpha = 0.08f * tint),
                Color.Transparent,
                Color.Black.copy(alpha = if (p.isDark) 0.14f else 0.04f)
            )
        )

        this
            .clip(shape)
            .background(baseColor, shape)
            .drawWithContent {
                drawRect(brush = sheenBrush)
                drawContent()
            }
            .border(BorderStroke(rimDp, rimBrush), shape)
    }
}

/** Convenience card surface that adapts seamlessly between crisp studio hardware and Liquid Glass. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    accent: Color? = null,
    forceGlass: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val clickMod = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    val glass = LocalLiquidGlass.current
    if (glass.enabled || forceGlass) {
        Box(
            modifier = clickMod.liquidGlassSurface(shape = shape, accent = accent, forceGlass = forceGlass),
            content = content
        )
    } else {
        val p = PixelDeckTheme.palette
        Surface(
            color = p.surface,
            shape = shape,
            border = BorderStroke(1.dp, accent?.copy(alpha = 0.35f) ?: p.bezel),
            modifier = clickMod
        ) {
            Box(content = content)
        }
    }
}
