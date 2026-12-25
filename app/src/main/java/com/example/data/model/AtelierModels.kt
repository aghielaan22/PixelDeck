package com.example.data.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class AtelierBrush(val label: String) {
    PEN("Ink Pen"),
    IMPASTO("Impasto"),
    SPRAY("Spray"),
    MARKER("Marker"),
    RIBBON("Ribbon"),
    SYMMETRY("Mirror 4×")
}

enum class AtelierStyle(
    val label: String,
    val artistRef: String,
    val bgHex: String,
    val paletteHex: List<String>,
    val accentHex: String,
    val defaultBrush: AtelierBrush
) {
    VAN_GOGH(
        label = "Van Gogh",
        artistRef = "Impasto swirls & luminous gold",
        bgHex = "#101E3A",
        paletteHex = listOf("#F5C451", "#FFE78A", "#3D72B4", "#1F4275", "#76A8D8", "#4D8A6E"),
        accentHex = "#F5C451",
        defaultBrush = AtelierBrush.IMPASTO
    ),
    BASQUIAT(
        label = "Basquiat",
        artistRef = "Neo-expressionist crowns & raw marks",
        bgHex = "#141416",
        paletteHex = listOf("#F5C451", "#FF3B30", "#38C9FF", "#FFFFFF", "#FF7F3F", "#9E7BFF"),
        accentHex = "#FF3B30",
        defaultBrush = AtelierBrush.MARKER
    ),
    MONET(
        label = "Monet",
        artistRef = "Dappled light & pastel reflections",
        bgHex = "#D8E8EE",
        paletteHex = listOf("#4A7A8C", "#83B2A8", "#E6B2C6", "#F3E3A7", "#6E9271", "#A8B8DC"),
        accentHex = "#83B2A8",
        defaultBrush = AtelierBrush.IMPASTO
    ),
    KANDINSKY(
        label = "Kandinsky",
        artistRef = "Musical geometry & orbiting arcs",
        bgHex = "#F3ECE1",
        paletteHex = listOf("#1C2230", "#D94436", "#E7A929", "#28589C", "#548C72", "#C4638E"),
        accentHex = "#28589C",
        defaultBrush = AtelierBrush.PEN
    ),
    HARING(
        label = "Haring Pop",
        artistRef = "Bold outlines & radiant action lines",
        bgHex = "#FFF3C4",
        paletteHex = listOf("#111111", "#FF2E63", "#08D9D6", "#FF9A00", "#6C5CE7", "#FFFFFF"),
        accentHex = "#FF2E63",
        defaultBrush = AtelierBrush.MARKER
    ),
    UKIYOE(
        label = "Ukiyo-e",
        artistRef = "Woodblock waves & crisp ink contours",
        bgHex = "#ECE4D0",
        paletteHex = listOf("#1D3557", "#457B9D", "#E63946", "#D6A954", "#2B2D42", "#F4F1DE"),
        accentHex = "#E63946",
        defaultBrush = AtelierBrush.RIBBON
    ),
    BAUHAUS(
        label = "Bauhaus",
        artistRef = "Modernist vector balance & grids",
        bgHex = "#F5F1E6",
        paletteHex = listOf("#1C1C1E", "#E03A2F", "#F2B705", "#2457A7", "#4A8567", "#D9D2C5"),
        accentHex = "#E03A2F",
        defaultBrush = AtelierBrush.PEN
    ),
    NEON_SYNTH(
        label = "Neon Glow",
        artistRef = "Luminous vector trails on obsidian",
        bgHex = "#090B12",
        paletteHex = listOf("#35F2B8", "#5B9DFF", "#FF6B57", "#C87BFF", "#F5C451", "#FFFFFF"),
        accentHex = "#35F2B8",
        defaultBrush = AtelierBrush.RIBBON
    )
}

enum class AtelierMotionMode(val label: String) {
    STILL("Static"),
    DRAW_ON("Trim Paths"),
    BREATHE("Breathe"),
    ORBIT("Vortex"),
    BEAT_PULSE("Beat Sync")
}

enum class AtelierPrimitiveKind {
    POLYLINE,
    CIRCLE,
    RECT,
    TRIANGLE,
    SWIRL,
    CROWN,
    DOT_CLUSTER
}

data class VecPoint(val x: Float, val y: Float)

/** Normalized (0f..1f) stroke or vector primitive on a layer. */
data class AtelierStroke(
    val id: Long,
    val layerIndex: Int,
    val brush: AtelierBrush,
    val kind: AtelierPrimitiveKind = AtelierPrimitiveKind.POLYLINE,
    val colorHex: String,
    val widthFrac: Float, // relative to canvas size (e.g. 0.008f .. 0.045f)
    val points: List<VecPoint>,
    val filled: Boolean = false,
    val alpha: Float = 1f,
    val isSmartSnapped: Boolean = false
)

data class AtelierLayer(
    val index: Int,
    val name: String,
    val visible: Boolean = true
)

data class AtelierPresetArtwork(
    val id: String,
    val title: String,
    val subtitle: String,
    val style: AtelierStyle,
    val strokes: List<AtelierStroke>
)

data class AtelierArtworkResult(
    val title: String,
    val artistNote: String,
    val bgHex: String,
    val strokes: List<AtelierStroke>
)

val ATELIER_SAMPLE_PROMPTS = listOf(
    "Starry night lighthouse over swirling ocean waves",
    "Golden crown roaring lion street-art portrait",
    "Floating lotus pond under pastel sunrise",
    "Musical cosmos with orbiting rings and triangles",
    "Great wave crashing near red torii gate",
    "Electric boombox radiating neon soundwaves"
)

object AtelierBuiltIns {

    private fun starrySwirl(): AtelierPresetArtwork {
        val strokes = mutableListOf<AtelierStroke>()
        var id = 1L
        // Background sky swirls (Layer 0)
        val swirlCenters = listOf(
            VecPoint(0.24f, 0.24f) to "#3D72B4",
            VecPoint(0.68f, 0.20f) to "#76A8D8",
            VecPoint(0.50f, 0.42f) to "#3D72B4",
            VecPoint(0.82f, 0.34f) to "#F5C451"
        )
        swirlCenters.forEach { (center, hex) ->
            strokes.add(
                AtelierStroke(
                    id = id++,
                    layerIndex = 0,
                    brush = AtelierBrush.IMPASTO,
                    kind = AtelierPrimitiveKind.SWIRL,
                    colorHex = hex,
                    widthFrac = 0.022f,
                    points = listOf(center, VecPoint(center.x + 0.14f, center.y)),
                    alpha = 0.88f
                )
            )
        }
        // Luminous moon & stars (Layer 1)
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 1, brush = AtelierBrush.IMPASTO,
                kind = AtelierPrimitiveKind.CIRCLE, colorHex = "#F5C451",
                widthFrac = 0.018f, points = listOf(VecPoint(0.78f, 0.20f), VecPoint(0.88f, 0.20f)),
                filled = true
            )
        )
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 1, brush = AtelierBrush.IMPASTO,
                kind = AtelierPrimitiveKind.CIRCLE, colorHex = "#FFE78A",
                widthFrac = 0.014f, points = listOf(VecPoint(0.78f, 0.20f), VecPoint(0.92f, 0.20f)),
                filled = false, alpha = 0.7f
            )
        )
        // Rolling hills wave lines (Layer 1)
        val hillPts = (0..18).map { i ->
            val x = i / 18f
            val y = 0.72f - sin(x * PI * 2.2).toFloat() * 0.06f
            VecPoint(x, y)
        }
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 1, brush = AtelierBrush.IMPASTO,
                kind = AtelierPrimitiveKind.POLYLINE, colorHex = "#1F4275",
                widthFrac = 0.045f, points = hillPts
            )
        )
        val ridgePts = (0..18).map { i ->
            val x = i / 18f
            val y = 0.83f + sin(x * PI * 2.8).toFloat() * 0.04f
            VecPoint(x, y)
        }
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 1, brush = AtelierBrush.IMPASTO,
                kind = AtelierPrimitiveKind.POLYLINE, colorHex = "#4D8A6E",
                widthFrac = 0.036f, points = ridgePts
            )
        )
        // Bold dark cypress silhouette (Layer 2)
        val cypress = listOf(
            VecPoint(0.22f, 0.96f), VecPoint(0.20f, 0.74f), VecPoint(0.24f, 0.52f),
            VecPoint(0.21f, 0.34f), VecPoint(0.26f, 0.18f), VecPoint(0.29f, 0.38f),
            VecPoint(0.26f, 0.62f), VecPoint(0.30f, 0.96f)
        )
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 2, brush = AtelierBrush.IMPASTO,
                kind = AtelierPrimitiveKind.POLYLINE, colorHex = "#0B1626",
                widthFrac = 0.035f, points = cypress
            )
        )
        // Glowing star specks
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 2, brush = AtelierBrush.SPRAY,
                kind = AtelierPrimitiveKind.DOT_CLUSTER, colorHex = "#FFE78A",
                widthFrac = 0.02f, points = listOf(
                    VecPoint(0.18f, 0.15f), VecPoint(0.38f, 0.12f), VecPoint(0.55f, 0.18f),
                    VecPoint(0.42f, 0.28f), VecPoint(0.62f, 0.30f), VecPoint(0.14f, 0.36f)
                )
            )
        )
        return AtelierPresetArtwork(
            id = "starry_swirl",
            title = "Starry Swirl",
            subtitle = "Impasto night study",
            style = AtelierStyle.VAN_GOGH,
            strokes = strokes
        )
    }

    private fun neoCrown(): AtelierPresetArtwork {
        val strokes = mutableListOf<AtelierStroke>()
        var id = 100L
        // Raw spray backdrop
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 0, brush = AtelierBrush.SPRAY,
                kind = AtelierPrimitiveKind.RECT, colorHex = "#FF3B30",
                widthFrac = 0.014f, points = listOf(VecPoint(0.14f, 0.44f), VecPoint(0.86f, 0.86f)),
                filled = true, alpha = 0.85f
            )
        )
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 0, brush = AtelierBrush.MARKER,
                kind = AtelierPrimitiveKind.CIRCLE, colorHex = "#38C9FF",
                widthFrac = 0.022f, points = listOf(VecPoint(0.50f, 0.62f), VecPoint(0.72f, 0.62f)),
                filled = false
            )
        )
        // Iconic 3-peak crown
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 1, brush = AtelierBrush.MARKER,
                kind = AtelierPrimitiveKind.CROWN, colorHex = "#F5C451",
                widthFrac = 0.026f, points = listOf(VecPoint(0.24f, 0.16f), VecPoint(0.76f, 0.40f))
            )
        )
        // Jagged mask face lines
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 2, brush = AtelierBrush.MARKER,
                kind = AtelierPrimitiveKind.POLYLINE, colorHex = "#FFFFFF",
                widthFrac = 0.02f, points = listOf(
                    VecPoint(0.32f, 0.56f), VecPoint(0.42f, 0.50f), VecPoint(0.44f, 0.62f),
                    VecPoint(0.34f, 0.64f), VecPoint(0.32f, 0.56f)
                )
            )
        )
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 2, brush = AtelierBrush.MARKER,
                kind = AtelierPrimitiveKind.POLYLINE, colorHex = "#FFFFFF",
                widthFrac = 0.02f, points = listOf(
                    VecPoint(0.58f, 0.52f), VecPoint(0.68f, 0.54f), VecPoint(0.66f, 0.64f),
                    VecPoint(0.56f, 0.62f), VecPoint(0.58f, 0.52f)
                )
            )
        )
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 2, brush = AtelierBrush.MARKER,
                kind = AtelierPrimitiveKind.POLYLINE, colorHex = "#141416",
                widthFrac = 0.024f, points = listOf(
                    VecPoint(0.30f, 0.74f), VecPoint(0.72f, 0.74f)
                )
            )
        )
        for (i in 0..5) {
            val x = 0.34f + i * 0.07f
            strokes.add(
                AtelierStroke(
                    id = id++, layerIndex = 2, brush = AtelierBrush.MARKER,
                    kind = AtelierPrimitiveKind.POLYLINE, colorHex = "#FFFFFF",
                    widthFrac = 0.015f, points = listOf(VecPoint(x, 0.70f), VecPoint(x, 0.79f))
                )
            )
        }
        return AtelierPresetArtwork(
            id = "neo_crown",
            title = "Neo Crown",
            subtitle = "Street-art emblem",
            style = AtelierStyle.BASQUIAT,
            strokes = strokes
        )
    }

    private fun bauhausOrbit(): AtelierPresetArtwork {
        val strokes = mutableListOf<AtelierStroke>()
        var id = 200L
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 0, brush = AtelierBrush.PEN,
                kind = AtelierPrimitiveKind.CIRCLE, colorHex = "#28589C",
                widthFrac = 0.015f, points = listOf(VecPoint(0.46f, 0.48f), VecPoint(0.78f, 0.48f)),
                filled = true
            )
        )
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 0, brush = AtelierBrush.PEN,
                kind = AtelierPrimitiveKind.TRIANGLE, colorHex = "#D94436",
                widthFrac = 0.014f, points = listOf(VecPoint(0.16f, 0.80f), VecPoint(0.66f, 0.24f)),
                filled = true, alpha = 0.9f
            )
        )
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 1, brush = AtelierBrush.PEN,
                kind = AtelierPrimitiveKind.CIRCLE, colorHex = "#E7A929",
                widthFrac = 0.012f, points = listOf(VecPoint(0.70f, 0.30f), VecPoint(0.84f, 0.30f)),
                filled = true
            )
        )
        // Intersecting geometric chords
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 2, brush = AtelierBrush.PEN,
                kind = AtelierPrimitiveKind.POLYLINE, colorHex = "#1C2230",
                widthFrac = 0.014f, points = listOf(VecPoint(0.08f, 0.62f), VecPoint(0.92f, 0.28f))
            )
        )
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 2, brush = AtelierBrush.PEN,
                kind = AtelierPrimitiveKind.POLYLINE, colorHex = "#1C2230",
                widthFrac = 0.012f, points = listOf(VecPoint(0.18f, 0.22f), VecPoint(0.84f, 0.84f))
            )
        )
        val ringPts = (0..24).map { i ->
            val a = i * (2f * PI.toFloat() / 24f)
            VecPoint(0.46f + cos(a) * 0.36f, 0.48f + sin(a) * 0.36f)
        }
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 2, brush = AtelierBrush.PEN,
                kind = AtelierPrimitiveKind.POLYLINE, colorHex = "#1C2230",
                widthFrac = 0.008f, points = ringPts
            )
        )
        return AtelierPresetArtwork(
            id = "bauhaus_orbit",
            title = "Musical Orbit",
            subtitle = "Kandinsky vector study",
            style = AtelierStyle.KANDINSKY,
            strokes = strokes
        )
    }

    private fun neonVortex(): AtelierPresetArtwork {
        val strokes = mutableListOf<AtelierStroke>()
        var id = 300L
        listOf(
            "#35F2B8" to 0.36f,
            "#5B9DFF" to 0.28f,
            "#C87BFF" to 0.20f,
            "#FF6B57" to 0.12f
        ).forEachIndexed { idx, (hex, rad) ->
            strokes.add(
                AtelierStroke(
                    id = id++, layerIndex = idx.coerceAtMost(2), brush = AtelierBrush.RIBBON,
                    kind = AtelierPrimitiveKind.SWIRL, colorHex = hex,
                    widthFrac = 0.016f, points = listOf(VecPoint(0.5f, 0.5f), VecPoint(0.5f + rad, 0.5f)),
                    alpha = 0.92f
                )
            )
        }
        strokes.add(
            AtelierStroke(
                id = id++, layerIndex = 2, brush = AtelierBrush.PEN,
                kind = AtelierPrimitiveKind.CIRCLE, colorHex = "#F5C451",
                widthFrac = 0.012f, points = listOf(VecPoint(0.5f, 0.5f), VecPoint(0.56f, 0.5f)),
                filled = true
            )
        )
        return AtelierPresetArtwork(
            id = "neon_vortex",
            title = "Neon Vortex",
            subtitle = "Vector motion ribbons",
            style = AtelierStyle.NEON_SYNTH,
            strokes = strokes
        )
    }

    val all: List<AtelierPresetArtwork> = listOf(
        starrySwirl(),
        neoCrown(),
        bauhausOrbit(),
        neonVortex()
    )
}
