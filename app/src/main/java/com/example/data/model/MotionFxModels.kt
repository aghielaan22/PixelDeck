package com.example.data.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

enum class FxEasing(val label: String) {
    LINEAR("Linear"),
    SMOOTH("Smooth"),
    BOUNCE("Bounce"),
    ELASTIC("Elastic");

    fun apply(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return when (this) {
            LINEAR -> x
            SMOOTH -> x * x * (3f - 2f * x)
            BOUNCE -> easeOutBounce(x)
            ELASTIC -> {
                if (x == 0f || x == 1f) x
                else {
                    val c4 = (2.0 * PI) / 3.0
                    (2.0.pow(-10.0 * x) * sin((x * 10.0 - 0.75) * c4) + 1.0).toFloat()
                }
            }
        }
    }

    private fun easeOutBounce(x: Float): Float {
        val n1 = 7.5625f
        val d1 = 2.75f
        return when {
            x < 1f / d1 -> n1 * x * x
            x < 2f / d1 -> {
                val t = x - 1.5f / d1
                n1 * t * t + 0.75f
            }
            x < 2.5f / d1 -> {
                val t = x - 2.25f / d1
                n1 * t * t + 0.9375f
            }
            else -> {
                val t = x - 2.625f / d1
                n1 * t * t + 0.984375f
            }
        }
    }
}

enum class FxParticleStyle(val label: String) {
    NONE("Off"),
    DUST("Dust"),
    SPARKS("Sparks"),
    SNOW("Snow"),
    CONFETTI("Confetti")
}

data class FxKeyframe(
    val id: String,
    /** Normalized timeline time in 0f..1f */
    val time: Float,
    /** Normalized X offset (-0.5f..0.5f) */
    val posX: Float = 0f,
    /** Normalized Y offset (-0.5f..0.5f) */
    val posY: Float = 0f,
    val scale: Float = 1f,
    /** Rotation angle in degrees */
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    /** Halation glow boost at keyframe (0f..1f) */
    val glow: Float = 0.15f,
    val easing: FxEasing = FxEasing.SMOOTH
)

data class MotionFxLayerState(
    val titleText: String = "PIXELDECK",
    val subtitleText: String = "AFTER DARK SESSION",
    val showTitleOverlay: Boolean = true,
    val titleColorHex: String = "#FFFFFF",
    val accentColorHex: String = "#4DE1FF",
    val durationSec: Float = 4f,
    val particleStyle: FxParticleStyle = FxParticleStyle.SPARKS,
    val particleAmount: Float = 0.55f,
    /** FX Stack parameters */
    val chromaticSplit: Float = 0.18f,
    val scanlines: Float = 0.22f,
    val vhsJitter: Float = 0.08f,
    val halationGlow: Float = 0.30f,
    val vignette: Float = 0.35f,
    val beatReactive: Boolean = true,
    val keyframes: List<FxKeyframe> = defaultMotionFxKeyframes()
)

fun defaultMotionFxKeyframes(): List<FxKeyframe> = listOf(
    FxKeyframe(
        id = "kf_start",
        time = 0f,
        posX = 0f,
        posY = 0.03f,
        scale = 0.92f,
        rotation = -2f,
        opacity = 0.88f,
        glow = 0.18f,
        easing = FxEasing.SMOOTH
    ),
    FxKeyframe(
        id = "kf_mid",
        time = 0.5f,
        posX = 0f,
        posY = -0.02f,
        scale = 1.06f,
        rotation = 1.5f,
        opacity = 1f,
        glow = 0.55f,
        easing = FxEasing.ELASTIC
    ),
    FxKeyframe(
        id = "kf_end",
        time = 1f,
        posX = 0f,
        posY = 0.03f,
        scale = 0.92f,
        rotation = -2f,
        opacity = 0.88f,
        glow = 0.18f,
        easing = FxEasing.SMOOTH
    )
)

data class FxSample(
    val posX: Float,
    val posY: Float,
    val scale: Float,
    val rotation: Float,
    val opacity: Float,
    val glow: Float
)

fun interpolateKeyframes(keyframes: List<FxKeyframe>, time: Float): FxSample {
    val t = time.coerceIn(0f, 1f)
    if (keyframes.isEmpty()) return FxSample(0f, 0f, 1f, 0f, 1f, 0f)
    val sorted = keyframes.sortedBy { it.time }
    if (t <= sorted.first().time || sorted.size == 1) {
        val k = sorted.first()
        return FxSample(k.posX, k.posY, k.scale, k.rotation, k.opacity, k.glow)
    }
    if (t >= sorted.last().time) {
        val k = sorted.last()
        return FxSample(k.posX, k.posY, k.scale, k.rotation, k.opacity, k.glow)
    }
    val rightIdx = sorted.indexOfFirst { it.time >= t }.coerceAtLeast(1)
    val a = sorted[rightIdx - 1]
    val b = sorted[rightIdx]
    val span = (b.time - a.time).coerceAtLeast(0.0001f)
    val local = ((t - a.time) / span).coerceIn(0f, 1f)
    val e = b.easing.apply(local)
    return FxSample(
        posX = a.posX + (b.posX - a.posX) * e,
        posY = a.posY + (b.posY - a.posY) * e,
        scale = a.scale + (b.scale - a.scale) * e,
        rotation = a.rotation + (b.rotation - a.rotation) * e,
        opacity = a.opacity + (b.opacity - a.opacity) * e,
        glow = a.glow + (b.glow - a.glow) * e
    )
}

val MOTION_FX_SAMPLE_TITLES = listOf(
    "PIXELDECK" to "AFTER DARK SESSION",
    "NEON DRIFT" to "SYNTH VISUAL LOOP",
    "ANALOG TAPE" to "SIDE A · TRACK 01",
    "SUNSET REEL" to "CHROME EDITION",
    "PULSE LAB" to "AUDIO REACTIVE MIX"
)

fun subtleMotionCycle(t: Float): Float = (0.5f + 0.5f * cos(t * 2f * PI.toFloat()))
