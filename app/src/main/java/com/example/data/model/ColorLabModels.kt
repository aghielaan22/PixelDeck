package com.example.data.model

/**
 * Lightroom-inspired color grading parameters powering Color Lab.
 * All values are normalized floats with intuitive neutral defaults.
 */
data class ColorGrade(
    val name: String = "Neutral",
    val exposure: Float = 0f,       // -1f..1f
    val contrast: Float = 0f,       // -1f..1f
    val warmth: Float = 0f,         // -1f (cool) .. 1f (warm)
    val tint: Float = 0f,           // -1f (green) .. 1f (magenta)
    val saturation: Float = 0f,     // -1f (B&W) .. 1f (vivid)
    val highlights: Float = 0f,     // -1f..1f
    val shadows: Float = 0f,        // -1f..1f
    val vignette: Float = 0f,       // 0f..1f
    val grain: Float = 0f,          // 0f..1f
    val crtGlow: Float = 0f,        // 0f..1f
    val splitToneHex: String = "#000000",
    val splitToneStrength: Float = 0f // 0f..0.45f
)

data class ColorPresetLook(
    val id: String,
    val label: String,
    val accentHex: String,
    val grade: ColorGrade
)

val COLOR_LAB_PRESETS: List<ColorPresetLook> = listOf(
    ColorPresetLook("raw", "Raw", "#94A3B8", ColorGrade(name = "Raw")),
    ColorPresetLook(
        "tokyo_neon", "Tokyo Neon", "#35F2B8",
        ColorGrade(
            name = "Tokyo Neon", exposure = 0.08f, contrast = 0.28f, warmth = -0.32f,
            tint = 0.28f, saturation = 0.34f, vignette = 0.42f, grain = 0.18f, crtGlow = 0.28f,
            splitToneHex = "#0EA5E9", splitToneStrength = 0.22f
        )
    ),
    ColorPresetLook(
        "warm_film", "Warm Film", "#F5C451",
        ColorGrade(
            name = "Warm Film", exposure = 0.06f, contrast = 0.14f, warmth = 0.36f,
            tint = 0.05f, saturation = 0.12f, shadows = 0.18f, highlights = -0.14f,
            vignette = 0.26f, grain = 0.30f, splitToneHex = "#F59E0B", splitToneStrength = 0.14f
        )
    ),
    ColorPresetLook(
        "kyoto_fade", "Kyoto Fade", "#86EFAC",
        ColorGrade(
            name = "Kyoto Fade", exposure = 0.05f, contrast = -0.18f, warmth = 0.12f,
            tint = -0.10f, saturation = -0.16f, shadows = 0.32f, vignette = 0.18f, grain = 0.22f,
            splitToneHex = "#10B981", splitToneStrength = 0.12f
        )
    ),
    ColorPresetLook(
        "risograph", "Risograph", "#FF6B57",
        ColorGrade(
            name = "Risograph", exposure = 0.08f, contrast = 0.38f, warmth = 0.24f,
            tint = 0.18f, saturation = 0.42f, grain = 0.48f, vignette = 0.15f,
            splitToneHex = "#FF6B57", splitToneStrength = 0.18f
        )
    ),
    ColorPresetLook(
        "noir_print", "Noir Print", "#CBD5E1",
        ColorGrade(
            name = "Noir Print", exposure = 0.04f, contrast = 0.52f, saturation = -1f,
            highlights = 0.18f, shadows = -0.24f, vignette = 0.54f, grain = 0.38f
        )
    ),
    ColorPresetLook(
        "crt_phosphor", "CRT Glow", "#38BDF8",
        ColorGrade(
            name = "CRT Glow", exposure = 0.04f, contrast = 0.22f, warmth = -0.24f,
            tint = -0.22f, saturation = 0.22f, crtGlow = 0.62f, vignette = 0.48f, grain = 0.28f,
            splitToneHex = "#35F2B8", splitToneStrength = 0.20f
        )
    ),
    ColorPresetLook(
        "vaporwave", "Vaporwave", "#E879F9",
        ColorGrade(
            name = "Vaporwave", exposure = 0.10f, contrast = 0.20f, warmth = -0.20f,
            tint = 0.46f, saturation = 0.44f, crtGlow = 0.36f, vignette = 0.30f, grain = 0.16f,
            splitToneHex = "#A855F7", splitToneStrength = 0.28f
        )
    )
)

val COLOR_LAB_SAMPLE_MOODS = listOf(
    "Rainy Tokyo midnight neon",
    "Sun-bleached 1978 polaroid",
    "Moody indie album cover",
    "Vintage arcade phosphor glow",
    "Crisp Nordic morning light"
)
