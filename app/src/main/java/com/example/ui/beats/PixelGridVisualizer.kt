package com.example.ui.beats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.example.data.audio.VIZ_COLS
import com.example.data.audio.VIZ_ROWS
import com.example.ui.theme.PixelDeckTheme
import kotlin.math.roundToInt

/**
 * Animated 8-column x 20-row discrete LED pixel-grid visualizer paired with each trigger pad.
 */
@Composable
fun PixelGridVisualizer(
    columnLevels: FloatArray,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val p = PixelDeckTheme.palette
    val dimCell = p.surfaceElevated.copy(alpha = if (p.isDark) 0.52f else 0.75f)
    val peakCell = if (p.isDark) Color.White.copy(alpha = 0.94f) else p.inkPrimary

    Canvas(modifier = modifier.fillMaxSize()) {
        val gapX = size.width * 0.035f
        val gapY = size.height * 0.02f
        val cellW = (size.width - gapX * (VIZ_COLS - 1)) / VIZ_COLS
        val cellH = (size.height - gapY * (VIZ_ROWS - 1)) / VIZ_ROWS
        val corner = CornerRadius(cellW.coerceAtMost(cellH) * 0.25f)

        for (col in 0 until VIZ_COLS) {
            val rawLevel = columnLevels.getOrNull(col)?.coerceIn(0f, 1f) ?: 0f
            val litRows = (rawLevel * VIZ_ROWS).roundToInt()
            val x = col * (cellW + gapX)

            for (row in 0 until VIZ_ROWS) {
                val fromBottom = (VIZ_ROWS - 1) - row
                val y = row * (cellH + gapY)
                val color = when {
                    litRows == 0 -> dimCell
                    fromBottom == litRows - 1 && litRows >= 2 -> peakCell
                    fromBottom < litRows -> {
                        val energyRatio = fromBottom.toFloat() / VIZ_ROWS.toFloat()
                        accentColor.copy(alpha = (0.55f + energyRatio * 0.45f).coerceIn(0.45f, 1f))
                    }
                    else -> dimCell
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, y),
                    size = Size(cellW, cellH),
                    cornerRadius = corner
                )
            }
        }
    }
}
