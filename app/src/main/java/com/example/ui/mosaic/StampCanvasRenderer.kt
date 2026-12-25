package com.example.ui.mosaic

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.CURATED_PALETTES
import com.example.data.model.SeededRandom
import com.example.data.model.StampMotifFamily
import com.example.data.model.StampPalette
import com.example.data.model.StampTile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object StampCanvasRenderer {

    private fun paletteById(id: String): StampPalette =
        CURATED_PALETTES.firstOrNull { it.id == id } ?: CURATED_PALETTES.first()

    private fun colorAt(palette: StampPalette, idx: Int): Int {
        val hex = palette.colorsHex[idx.mod(palette.colorsHex.size)]
        return runCatching { Color.parseColor(hex) }.getOrDefault(Color.DKGRAY)
    }

    fun drawStamp(
        canvas: Canvas,
        bounds: RectF,
        tile: StampTile,
        perforated: Boolean
    ) {
        val palette = paletteById(tile.paletteId)
        val paperInt = runCatching { Color.parseColor(palette.paperHex) }.getOrDefault(Color.WHITE)
        val bgInt = colorAt(palette, tile.bgIndex)
        val primaryInt = colorAt(palette, tile.primaryIndex)
        val secondaryInt = colorAt(palette, tile.secondaryIndex)
        val accentInt = colorAt(palette, tile.accentIndex)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = bounds.width()
        val h = bounds.height()
        val pad = min(w, h) * (if (perforated) 0.11f else 0.055f)

        // Stamp paper card (with optional scalloped perforated outer border)
        val paperPath = if (perforated) {
            buildPerforatedPath(bounds, notchCountLong = 9)
        } else {
            Path().apply {
                val r = min(w, h) * 0.03f
                addRoundRect(bounds, r, r, Path.Direction.CW)
            }
        }
        paint.style = Paint.Style.FILL
        paint.color = paperInt
        canvas.drawPath(paperPath, paint)

        // Hairline ink border around non-perforated stamps
        if (!perforated) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = maxOf(1f, min(w, h) * 0.012f)
            paint.color = Color.argb(45, 0, 0, 0)
            canvas.drawPath(paperPath, paint)
        }

        // Inner printed artwork frame
        val artRect = RectF(
            bounds.left + pad,
            bounds.top + pad,
            bounds.right - pad,
            bounds.bottom - pad
        )
        val rng = SeededRandom(tile.tileSeed)

        canvas.save()
        canvas.clipRect(artRect)
        // Base ink fill
        paint.style = Paint.Style.FILL
        paint.color = bgInt
        canvas.drawRect(artRect, paint)

        // Rotate motif around artwork center in 90-degree increments
        canvas.rotate(
            (tile.rotationQuarter % 4) * 90f,
            artRect.centerX(),
            artRect.centerY()
        )
        val size = min(artRect.width(), artRect.height())
        val cx = artRect.centerX()
        val cy = artRect.centerY()
        val left = cx - size / 2f
        val top = cy - size / 2f

        when (tile.motif) {
            StampMotifFamily.DIAGONAL_SPLIT -> {
                val path = Path().apply {
                    moveTo(left, top)
                    lineTo(left + size, top)
                    lineTo(left, top + size)
                    close()
                }
                paint.color = primaryInt
                canvas.drawPath(path, paint)
                paint.color = secondaryInt
                canvas.drawCircle(left + size * 0.68f, top + size * 0.68f, size * 0.24f, paint)
                paint.color = accentInt
                canvas.drawCircle(left + size * 0.28f, top + size * 0.28f, size * 0.14f, paint)
            }

            StampMotifFamily.MODULAR_GRID -> {
                val cells = 2 + (tile.detailDensity % 2)
                val cell = size / cells
                for (r in 0 until cells) {
                    for (c in 0 until cells) {
                        val pick = rng.nextInt(4)
                        paint.color = when (pick) {
                            0 -> primaryInt
                            1 -> secondaryInt
                            2 -> accentInt
                            else -> bgInt
                        }
                        val cxCell = left + c * cell
                        val cyCell = top + r * cell
                        val rect = RectF(cxCell, cyCell, cxCell + cell, cyCell + cell)
                        if (rng.nextFloat() < 0.5f) {
                            canvas.drawOval(rect, paint)
                        } else {
                            canvas.drawRect(rect, paint)
                        }
                    }
                }
            }

            StampMotifFamily.CHEVRON_BAND -> {
                val bands = 3 + (tile.detailDensity % 3)
                val step = size / bands
                for (i in -1..bands) {
                    val y = top + i * step
                    val p = Path().apply {
                        moveTo(left, y + step * 0.6f)
                        lineTo(cx, y)
                        lineTo(left + size, y + step * 0.6f)
                        lineTo(left + size, y + step)
                        lineTo(cx, y + step * 0.42f)
                        lineTo(left, y + step)
                        close()
                    }
                    paint.color = when (i.mod(3)) {
                        0 -> primaryInt
                        1 -> secondaryInt
                        else -> accentInt
                    }
                    canvas.drawPath(p, paint)
                }
            }

            StampMotifFamily.CONCENTRIC_SQUARE -> {
                val layers = 4
                for (i in 0 until layers) {
                    val inset = size * (i * 0.115f)
                    paint.color = when (i) {
                        0 -> primaryInt
                        1 -> bgInt
                        2 -> secondaryInt
                        else -> accentInt
                    }
                    val r = RectF(left + inset, top + inset, left + size - inset, top + size - inset)
                    canvas.drawRect(r, paint)
                }
                paint.color = primaryInt
                canvas.drawCircle(cx, cy, size * 0.1f, paint)
            }

            StampMotifFamily.STEPPED_PYRAMID -> {
                val steps = 4
                val sh = (size * 0.72f) / steps
                for (i in 0 until steps) {
                    val inset = (steps - 1 - i) * size * 0.095f
                    val yTop = top + size * 0.2f + i * sh
                    paint.color = if (i % 2 == 0) primaryInt else secondaryInt
                    canvas.drawRect(left + inset, yTop, left + size - inset, yTop + sh + 1f, paint)
                }
                paint.color = accentInt
                canvas.drawCircle(cx, top + size * 0.19f, size * 0.11f, paint)
            }

            StampMotifFamily.BOTANICAL_LEAF -> {
                // Stem
                paint.color = secondaryInt
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = size * 0.045f
                paint.strokeCap = Paint.Cap.ROUND
                val stem = Path().apply {
                    moveTo(cx, top + size * 0.92f)
                    quadTo(cx - size * 0.08f, cy, cx + size * 0.04f, top + size * 0.14f)
                }
                canvas.drawPath(stem, paint)
                paint.style = Paint.Style.FILL

                // Alternating mid-century leaves
                val pairs = 3
                for (i in 0 until pairs) {
                    val ly = top + size * (0.28f + i * 0.21f)
                    val leafSize = size * (0.23f - i * 0.015f)
                    paint.color = if (i % 2 == 0) primaryInt else accentInt
                    drawLeaf(canvas, cx, ly, leafSize, -1f, paint)
                    paint.color = if (i % 2 == 0) secondaryInt else primaryInt
                    drawLeaf(canvas, cx, ly + size * 0.04f, leafSize * 0.88f, 1f, paint)
                }
                paint.color = accentInt
                canvas.drawCircle(cx + size * 0.04f, top + size * 0.14f, size * 0.08f, paint)
            }

            StampMotifFamily.SOLAR_ARCH -> {
                // Sun disk peeking above arch
                paint.color = accentInt
                canvas.drawCircle(cx, top + size * 0.34f, size * 0.22f, paint)
                // Nested arches
                val archRadii = listOf(0.46f, 0.33f, 0.2f)
                val colors = listOf(primaryInt, bgInt, secondaryInt)
                archRadii.forEachIndexed { i, frac ->
                    val r = size * frac
                    paint.color = colors[i]
                    val oval = RectF(cx - r, top + size - r * 1.35f, cx + r, top + size + r * 0.65f)
                    canvas.drawArc(oval, 180f, 180f, true, paint)
                }
                // Horizon block
                paint.color = secondaryInt
                canvas.drawRect(left, top + size * 0.78f, left + size, top + size, paint)
            }

            StampMotifFamily.WAVE_RIBBON -> {
                val waves = 4
                val bandH = size / waves
                for (wIdx in 0..waves) {
                    val yBase = top + wIdx * bandH
                    val path = Path().apply {
                        moveTo(left - 2f, yBase)
                        cubicTo(
                            left + size * 0.3f, yBase - bandH * 0.55f,
                            left + size * 0.7f, yBase + bandH * 0.55f,
                            left + size + 2f, yBase
                        )
                        lineTo(left + size + 2f, top + size + 2f)
                        lineTo(left - 2f, top + size + 2f)
                        close()
                    }
                    paint.color = when (wIdx % 3) {
                        0 -> primaryInt
                        1 -> secondaryInt
                        else -> accentInt
                    }
                    canvas.drawPath(path, paint)
                }
            }

            StampMotifFamily.PETAL_BLOOM -> {
                val petals = 6 + (tile.detailDensity % 2) * 2
                paint.color = primaryInt
                for (i in 0 until petals) {
                    val angle = (i * 2f * PI.toFloat() / petals)
                    val px = cx + cos(angle) * size * 0.23f
                    val py = cy + sin(angle) * size * 0.23f
                    canvas.drawCircle(px, py, size * 0.16f, paint)
                }
                paint.color = secondaryInt
                canvas.drawCircle(cx, cy, size * 0.19f, paint)
                paint.color = accentInt
                canvas.drawCircle(cx, cy, size * 0.09f, paint)
            }

            StampMotifFamily.PEBBLE_CLUSTER -> {
                val count = 5
                for (i in 0 until count) {
                    val ox = left + size * (0.22f + rng.nextFloat() * 0.56f)
                    val oy = top + size * (0.22f + rng.nextFloat() * 0.56f)
                    val rw = size * (0.14f + rng.nextFloat() * 0.16f)
                    val rh = size * (0.11f + rng.nextFloat() * 0.16f)
                    paint.color = when (i % 3) {
                        0 -> primaryInt
                        1 -> secondaryInt
                        else -> accentInt
                    }
                    canvas.save()
                    canvas.rotate(rng.nextFloat() * 140f - 70f, ox, oy)
                    canvas.drawOval(RectF(ox - rw, oy - rh, ox + rw, oy + rh), paint)
                    canvas.restore()
                }
            }
        }

        canvas.restore()

        // Vintage postage denomination tag in lower corner
        val badgeSize = min(w, h) * 0.125f
        if (badgeSize >= 10f) {
            val badgeRect = RectF(
                artRect.right - badgeSize * 2.1f,
                artRect.bottom - badgeSize * 1.15f,
                artRect.right - badgeSize * 0.18f,
                artRect.bottom - badgeSize * 0.16f
            )
            paint.style = Paint.Style.FILL
            paint.color = paperInt
            canvas.drawRoundRect(badgeRect, badgeSize * 0.18f, badgeSize * 0.18f, paint)
            paint.color = Color.argb(220, 20, 22, 28)
            paint.textSize = badgeSize * 0.62f
            paint.textAlign = Paint.Align.CENTER
            paint.isFakeBoldText = true
            val textY = badgeRect.centerY() - (paint.descent() + paint.ascent()) / 2f
            canvas.drawText(tile.stampValueLabel, badgeRect.centerX(), textY, paint)
        }
    }

    private fun drawLeaf(canvas: Canvas, x: Float, y: Float, len: Float, dir: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(x, y)
            quadTo(x + dir * len * 0.65f, y - len * 0.52f, x + dir * len, y - len * 0.08f)
            quadTo(x + dir * len * 0.58f, y + len * 0.42f, x, y)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun buildPerforatedPath(bounds: RectF, notchCountLong: Int): Path {
        val path = Path()
        val w = bounds.width()
        val h = bounds.height()
        val notchSpacing = min(w, h) / 7f
        val notchRadius = notchSpacing * 0.28f
        val cols = maxOf(4, (w / notchSpacing).toInt())
        val rows = maxOf(4, (h / notchSpacing).toInt())
        val dx = w / cols
        val dy = h / rows

        path.moveTo(bounds.left, bounds.top)
        // Top edge
        for (i in 0 until cols) {
            val midX = bounds.left + (i + 0.5f) * dx
            path.lineTo(midX - notchRadius, bounds.top)
            path.arcTo(
                RectF(midX - notchRadius, bounds.top - notchRadius, midX + notchRadius, bounds.top + notchRadius),
                180f, -180f, false
            )
            path.lineTo(bounds.left + (i + 1) * dx, bounds.top)
        }
        // Right edge
        for (i in 0 until rows) {
            val midY = bounds.top + (i + 0.5f) * dy
            path.lineTo(bounds.right, midY - notchRadius)
            path.arcTo(
                RectF(bounds.right - notchRadius, midY - notchRadius, bounds.right + notchRadius, midY + notchRadius),
                -90f, -180f, false
            )
            path.lineTo(bounds.right, bounds.top + (i + 1) * dy)
        }
        // Bottom edge
        for (i in cols - 1 downTo 0) {
            val midX = bounds.left + (i + 0.5f) * dx
            path.lineTo(midX + notchRadius, bounds.bottom)
            path.arcTo(
                RectF(midX - notchRadius, bounds.bottom - notchRadius, midX + notchRadius, bounds.bottom + notchRadius),
                0f, -180f, false
            )
            path.lineTo(bounds.left + i * dx, bounds.bottom)
        }
        // Left edge
        for (i in rows - 1 downTo 0) {
            val midY = bounds.top + (i + 0.5f) * dy
            path.lineTo(bounds.left, midY + notchRadius)
            path.arcTo(
                RectF(bounds.left - notchRadius, midY - notchRadius, bounds.left + notchRadius, midY + notchRadius),
                90f, -180f, false
            )
            path.lineTo(bounds.left, bounds.top + i * dy)
        }
        path.close()
        return path
    }

    fun renderPosterBitmap(
        tiles: List<StampTile>,
        rows: Int,
        cols: Int,
        perforated: Boolean,
        paletteId: String,
        masterSeed: String
    ): Bitmap {
        val tileSize = 260
        val gap = 22
        val margin = 72
        val footerHeight = 96
        val width = margin * 2 + cols * tileSize + (cols - 1) * gap
        val height = margin * 2 + rows * tileSize + (rows - 1) * gap + footerHeight

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = paletteById(paletteId)
        val bg = if (palette.id == "arcade_dusk") Color.parseColor("#0B0D12") else Color.parseColor("#14171F")
        canvas.drawColor(bg)

        tiles.forEach { tile ->
            val left = (margin + tile.col * (tileSize + gap)).toFloat()
            val top = (margin + tile.row * (tileSize + gap)).toFloat()
            drawStamp(
                canvas = canvas,
                bounds = RectF(left, top, left + tileSize, top + tileSize),
                tile = tile,
                perforated = perforated
            )
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B4BDCB")
            textSize = 28f
            isFakeBoldText = true
            letterSpacing = 0.08f
        }
        val footerY = (height - margin * 0.65f)
        canvas.drawText("PIXELDECK · MOSAIC EDITION", margin.toFloat(), footerY, textPaint)
        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.color = Color.parseColor("#F5C451")
        canvas.drawText("SEED: $masterSeed  (${cols}×${rows})", (width - margin).toFloat(), footerY, textPaint)
        return bitmap
    }

    fun renderSingleStampBitmap(tile: StampTile, perforated: Boolean): Bitmap {
        val size = 720
        val pad = 48f
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#10131A"))
        drawStamp(canvas, RectF(pad, pad, size - pad, size - pad), tile, perforated)
        return bitmap
    }

    suspend fun saveBitmapToPictures(
        context: Context,
        bitmap: Bitmap,
        prefix: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safe = prefix.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "mosaic" }
            val fileName = "${safe}_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PixelDeck")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val uri = resolver.insert(collection, values) ?: error("Could not create MediaStore image entry.")
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: error("Could not write PNG output stream.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            fileName
        }
    }
}
