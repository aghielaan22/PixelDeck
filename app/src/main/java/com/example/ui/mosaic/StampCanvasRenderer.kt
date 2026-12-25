package com.example.ui.mosaic

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.CURATED_PALETTES
import com.example.data.model.PostmarkStyle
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

    private fun resolvePalette(
        tile: StampTile,
        customPalette: StampPalette?
    ): StampPalette {
        val list = if (customPalette != null) CURATED_PALETTES + customPalette else CURATED_PALETTES
        return tile.resolvePalette(list)
    }

    private fun paletteById(id: String, customPalette: StampPalette?): StampPalette {
        if (customPalette != null && customPalette.id == id) return customPalette
        return CURATED_PALETTES.firstOrNull { it.id == id } ?: CURATED_PALETTES.first()
    }

    private fun colorAt(palette: StampPalette, idx: Int): Int {
        val hex = palette.colorsHex[idx.mod(palette.colorsHex.size.coerceAtLeast(1))]
        return runCatching { Color.parseColor(hex) }.getOrDefault(Color.DKGRAY)
    }

    fun drawStamp(
        canvas: Canvas,
        bounds: RectF,
        tile: StampTile,
        perforated: Boolean,
        customPalette: StampPalette? = null,
        postmarkStyle: PostmarkStyle = PostmarkStyle.NONE,
        paperGrain: Float = 0f,
        colorShiftOffset: Int = 0
    ) {
        val palette = resolvePalette(tile, customPalette)
        val paperInt = runCatching { Color.parseColor(palette.paperHex) }.getOrDefault(Color.WHITE)
        val bgInt = colorAt(palette, tile.bgIndex + colorShiftOffset)
        val primaryInt = colorAt(palette, tile.primaryIndex + colorShiftOffset)
        val secondaryInt = colorAt(palette, tile.secondaryIndex + colorShiftOffset)
        val accentInt = colorAt(palette, tile.accentIndex + colorShiftOffset)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val w = bounds.width()
        val h = bounds.height()
        val pad = min(w, h) * (if (perforated) 0.11f else 0.055f)

        // Stamp paper card (with optional scalloped perforated outer border)
        val paperPath = if (perforated) {
            buildPerforatedPath(bounds)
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

            StampMotifFamily.SUNDIAL -> {
                val rayCount = 8 + (tile.detailDensity % 3) * 2
                paint.color = accentInt
                paint.style = Paint.Style.FILL
                for (i in 0 until rayCount) {
                    val angle = i * (360f / rayCount)
                    canvas.save()
                    canvas.rotate(angle, cx, cy)
                    val ray = Path().apply {
                        moveTo(cx - size * 0.045f, cy)
                        lineTo(cx, top + size * 0.04f)
                        lineTo(cx + size * 0.045f, cy)
                        close()
                    }
                    paint.color = if (i % 2 == 0) primaryInt else accentInt
                    canvas.drawPath(ray, paint)
                    canvas.restore()
                }
                paint.color = bgInt
                canvas.drawCircle(cx, cy, size * 0.25f, paint)
                paint.color = secondaryInt
                canvas.drawCircle(cx, cy, size * 0.18f, paint)
                paint.color = paperInt
                canvas.drawCircle(cx, cy, size * 0.07f, paint)
            }

            StampMotifFamily.ARCHWAY -> {
                // Tall mid-century architectural portal
                paint.color = primaryInt
                canvas.drawRect(left + size * 0.1f, top + size * 0.12f, left + size * 0.9f, top + size, paint)
                // Arch cutout
                val archRect = RectF(cx - size * 0.26f, top + size * 0.24f, cx + size * 0.26f, top + size * 0.78f)
                paint.color = bgInt
                canvas.drawArc(archRect, 180f, 180f, true, paint)
                canvas.drawRect(cx - size * 0.26f, top + size * 0.51f, cx + size * 0.26f, top + size, paint)
                // Rising orb & plinth line
                paint.color = accentInt
                canvas.drawCircle(cx, top + size * 0.56f, size * 0.15f, paint)
                paint.color = secondaryInt
                canvas.drawRect(left, top + size * 0.84f, left + size, top + size, paint)
            }

            StampMotifFamily.TYPO_MARK -> {
                val glyphs = listOf("A", "M", "P", "S", "X", "0", "4", "8", "K", "N")
                val glyph = glyphs[(tile.tileSeed.toInt().mod(glyphs.size)).coerceIn(0, glyphs.lastIndex)]
                // Diagonal color block behind giant bold glyph
                paint.color = primaryInt
                canvas.drawRect(left, top + size * 0.5f, left + size, top + size, paint)
                paint.color = accentInt
                canvas.drawCircle(left + size * 0.76f, top + size * 0.24f, size * 0.14f, paint)
                // Giant display letterform
                paint.color = secondaryInt
                paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                paint.textSize = size * 0.82f
                paint.textAlign = Paint.Align.CENTER
                val ty = cy - (paint.descent() + paint.ascent()) / 2f
                canvas.drawText(glyph, cx - size * 0.04f, ty, paint)
                paint.typeface = Typeface.DEFAULT
            }

            StampMotifFamily.BOTANICAL_LEAF -> {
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
                paint.color = accentInt
                canvas.drawCircle(cx, top + size * 0.34f, size * 0.22f, paint)
                val archRadii = listOf(0.46f, 0.33f, 0.2f)
                val colors = listOf(primaryInt, bgInt, secondaryInt)
                archRadii.forEachIndexed { i, frac ->
                    val r = size * frac
                    paint.color = colors[i]
                    val oval = RectF(cx - r, top + size - r * 1.35f, cx + r, top + size + r * 0.65f)
                    canvas.drawArc(oval, 180f, 180f, true, paint)
                }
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

        // Optional archival paper grain speckles inside the ink frame
        if (paperGrain > 0.02f && size >= 40f) {
            val dotRng = SeededRandom(tile.tileSeed xor 0x51A7L)
            val dotCount = (paperGrain * 56f).toInt().coerceIn(8, 65)
            val alpha = (paperGrain * 42f).toInt().coerceIn(8, 44)
            paint.style = Paint.Style.FILL
            for (d in 0 until dotCount) {
                val dx = artRect.left + dotRng.nextFloat() * artRect.width()
                val dy = artRect.top + dotRng.nextFloat() * artRect.height()
                val dr = maxOf(0.8f, size * (0.006f + dotRng.nextFloat() * 0.011f))
                paint.color = if (d % 2 == 0) Color.argb(alpha, 255, 248, 232) else Color.argb(alpha, 16, 18, 22)
                canvas.drawCircle(dx, dy, dr, paint)
            }
        }

        canvas.restore()

        // Authentic cancellation/postmark overlay
        val activePostmark = tile.postmarkOverride ?: postmarkStyle
        if (activePostmark != PostmarkStyle.NONE && min(w, h) >= 54f) {
            drawPostmark(canvas, bounds, activePostmark, tile.tileSeed, palette.paperHex)
        }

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
            paint.color = if (isDarkHex(palette.paperHex)) Color.argb(235, 242, 245, 248) else Color.argb(225, 20, 22, 28)
            paint.textSize = badgeSize * 0.62f
            paint.textAlign = Paint.Align.CENTER
            paint.isFakeBoldText = true
            val textY = badgeRect.centerY() - (paint.descent() + paint.ascent()) / 2f
            canvas.drawText(tile.stampValueLabel, badgeRect.centerX(), textY, paint)
        }
    }

    private fun isDarkHex(hex: String): Boolean {
        val c = runCatching { Color.parseColor(hex) }.getOrDefault(Color.WHITE)
        val lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
        return lum < 110
    }

    private fun drawPostmark(
        canvas: Canvas,
        bounds: RectF,
        style: PostmarkStyle,
        tileSeed: Long,
        paperHex: String
    ) {
        val darkPaper = isDarkHex(paperHex)
        val inkColor = if (darkPaper) Color.argb(120, 245, 240, 228) else Color.argb(125, 24, 24, 28)
        val stroke = maxOf(1.2f, min(bounds.width(), bounds.height()) * 0.014f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            this.style = Paint.Style.STROKE
            strokeWidth = stroke
        }
        val size = min(bounds.width(), bounds.height())

        canvas.save()
        canvas.clipRect(bounds)
        when (style) {
            PostmarkStyle.WAVY -> {
                val startX = bounds.left + size * 0.06f
                val endX = bounds.right - size * 0.2f
                val baseY = bounds.top + size * (0.24f + ((tileSeed % 3) * 0.08f))
                for (line in 0 until 3) {
                    val y = baseY + line * size * 0.065f
                    val path = Path().apply {
                        moveTo(startX, y)
                        cubicTo(
                            startX + (endX - startX) * 0.3f, y - size * 0.032f,
                            startX + (endX - startX) * 0.65f, y + size * 0.032f,
                            endX, y
                        )
                    }
                    canvas.drawPath(path, paint)
                }
            }
            PostmarkStyle.CIRCULAR -> {
                val cx = bounds.left + size * (0.22f + ((tileSeed % 3) * 0.06f))
                val cy = bounds.top + size * 0.25f
                val r = size * 0.21f
                canvas.drawCircle(cx, cy, r, paint)
                canvas.drawCircle(cx, cy, r * 0.72f, paint)
                paint.style = Paint.Style.FILL
                paint.textSize = r * 0.34f
                paint.textAlign = Paint.Align.CENTER
                paint.isFakeBoldText = true
                canvas.drawText("PDX", cx, cy - r * 0.06f, paint)
                canvas.drawText("2026", cx, cy + r * 0.34f, paint)
            }
            PostmarkStyle.AIRMAIL -> {
                val badgeW = size * 0.56f
                val badgeH = size * 0.16f
                val rect = RectF(
                    bounds.left + size * 0.08f,
                    bounds.top + size * 0.1f,
                    bounds.left + size * 0.08f + badgeW,
                    bounds.top + size * 0.1f + badgeH
                )
                canvas.save()
                canvas.rotate(-12f, rect.centerX(), rect.centerY())
                paint.color = if (darkPaper) Color.argb(165, 255, 107, 87) else Color.argb(170, 198, 54, 44)
                canvas.drawRect(rect, paint)
                paint.style = Paint.Style.FILL
                paint.textSize = badgeH * 0.56f
                paint.textAlign = Paint.Align.CENTER
                paint.isFakeBoldText = true
                val ty = rect.centerY() - (paint.descent() + paint.ascent()) / 2f
                canvas.drawText("PAR AVION", rect.centerX(), ty, paint)
                canvas.restore()
            }
            PostmarkStyle.NONE -> Unit
        }
        canvas.restore()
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

    private fun buildPerforatedPath(bounds: RectF): Path {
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
        for (i in 0 until cols) {
            val midX = bounds.left + (i + 0.5f) * dx
            path.lineTo(midX - notchRadius, bounds.top)
            path.arcTo(
                RectF(midX - notchRadius, bounds.top - notchRadius, midX + notchRadius, bounds.top + notchRadius),
                180f, -180f, false
            )
            path.lineTo(bounds.left + (i + 1) * dx, bounds.top)
        }
        for (i in 0 until rows) {
            val midY = bounds.top + (i + 0.5f) * dy
            path.lineTo(bounds.right, midY - notchRadius)
            path.arcTo(
                RectF(bounds.right - notchRadius, midY - notchRadius, bounds.right + notchRadius, midY + notchRadius),
                -90f, -180f, false
            )
            path.lineTo(bounds.right, bounds.top + (i + 1) * dy)
        }
        for (i in cols - 1 downTo 0) {
            val midX = bounds.left + (i + 0.5f) * dx
            path.lineTo(midX + notchRadius, bounds.bottom)
            path.arcTo(
                RectF(midX - notchRadius, bounds.bottom - notchRadius, midX + notchRadius, bounds.bottom + notchRadius),
                0f, -180f, false
            )
            path.lineTo(bounds.left + i * dx, bounds.bottom)
        }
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
        masterSeed: String,
        customPalette: StampPalette? = null,
        postmarkStyle: PostmarkStyle = PostmarkStyle.NONE,
        paperGrain: Float = 0f
    ): Bitmap {
        val tileSize = 260
        val gap = 22
        val margin = 72
        val footerHeight = 96
        val width = margin * 2 + cols * tileSize + (cols - 1) * gap
        val height = margin * 2 + rows * tileSize + (rows - 1) * gap + footerHeight

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = paletteById(paletteId, customPalette)
        val bg = if (isDarkHex(palette.paperHex)) Color.parseColor("#0B0D12") else Color.parseColor("#14171F")
        canvas.drawColor(bg)

        tiles.forEach { tile ->
            val left = (margin + tile.col * (tileSize + gap)).toFloat()
            val top = (margin + tile.row * (tileSize + gap)).toFloat()
            drawStamp(
                canvas = canvas,
                bounds = RectF(left, top, left + tileSize, top + tileSize),
                tile = tile,
                perforated = perforated,
                customPalette = customPalette,
                postmarkStyle = postmarkStyle,
                paperGrain = paperGrain
            )
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B4BDCB")
            textSize = 28f
            isFakeBoldText = true
            letterSpacing = 0.08f
        }
        val footerY = (height - margin * 0.65f)
        canvas.drawText("PIXELDECK · ${palette.name.uppercase()} EDITION", margin.toFloat(), footerY, textPaint)
        textPaint.textAlign = Paint.Align.RIGHT
        textPaint.color = Color.parseColor("#F5C451")
        canvas.drawText("SEED: $masterSeed  (${cols}×${rows})", (width - margin).toFloat(), footerY, textPaint)
        return bitmap
    }

    /** Renders exact Phone 9:20 (1080×2400) or Tablet/Desktop 16:10 (1920×1200) wallpaper. */
    fun renderWallpaperBitmap(
        tiles: List<StampTile>,
        rows: Int,
        cols: Int,
        width: Int,
        height: Int,
        perforated: Boolean,
        paletteId: String,
        customPalette: StampPalette?,
        postmarkStyle: PostmarkStyle,
        paperGrain: Float
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = paletteById(paletteId, customPalette)
        val bg = if (isDarkHex(palette.paperHex)) Color.parseColor("#080A0E") else Color.parseColor("#131720")
        canvas.drawColor(bg)

        if (tiles.isEmpty()) return bitmap
        val marginX = width * 0.07f
        val marginY = height * (if (height > width) 0.14f else 0.09f)
        val availW = width - marginX * 2f
        val availH = height - marginY * 2f
        val gap = min(width, height) * 0.018f
        val tileW = (availW - gap * (cols - 1)) / cols.coerceAtLeast(1)
        val tileH = (availH - gap * (rows - 1)) / rows.coerceAtLeast(1)
        val tileSize = min(tileW, tileH)

        val gridW = cols * tileSize + (cols - 1) * gap
        val gridH = rows * tileSize + (rows - 1) * gap
        val startX = (width - gridW) / 2f
        val startY = (height - gridH) / 2f

        tiles.forEach { tile ->
            val l = startX + tile.col * (tileSize + gap)
            val t = startY + tile.row * (tileSize + gap)
            drawStamp(
                canvas = canvas,
                bounds = RectF(l, t, l + tileSize, t + tileSize),
                tile = tile,
                perforated = perforated,
                customPalette = customPalette,
                postmarkStyle = postmarkStyle,
                paperGrain = paperGrain
            )
        }
        return bitmap
    }

    /** Renders a borderless 1024×1024 edge-to-edge repeating tileable pattern. */
    fun renderSeamlessTileBitmap(
        tiles: List<StampTile>,
        rows: Int,
        cols: Int,
        paletteId: String,
        customPalette: StampPalette?,
        paperGrain: Float
    ): Bitmap {
        val size = 1024
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = paletteById(paletteId, customPalette)
        canvas.drawColor(runCatching { Color.parseColor(palette.paperHex) }.getOrDefault(Color.WHITE))

        val n = min(cols, rows).coerceIn(2, 4)
        val cell = size.toFloat() / n
        for (r in 0 until n) {
            for (c in 0 until n) {
                val tile = tiles.getOrNull((r * cols + c) % tiles.size.coerceAtLeast(1)) ?: continue
                val l = c * cell
                val t = r * cell
                drawStamp(
                    canvas = canvas,
                    bounds = RectF(l, t, l + cell, t + cell),
                    tile = tile,
                    perforated = false,
                    customPalette = customPalette,
                    postmarkStyle = PostmarkStyle.NONE,
                    paperGrain = paperGrain
                )
            }
        }
        return bitmap
    }

    /**
     * Draws a single animated Kinetic Mosaic frame straight onto an Android Canvas.
     * Powers both looping MP4 exports and Live Stage Mode visuals.
     */
    fun drawKineticFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        tiles: List<StampTile>,
        rows: Int,
        cols: Int,
        perforated: Boolean,
        paletteId: String,
        customPalette: StampPalette?,
        postmarkStyle: PostmarkStyle,
        paperGrain: Float,
        motionStyle: com.example.data.model.KineticMotionStyle,
        phase: Float, // 0..2*PI loop phase
        beatEnergy: Float = 0f
    ) {
        val palette = paletteById(paletteId, customPalette)
        val bg = runCatching { Color.parseColor(palette.paperHex) }.getOrDefault(Color.parseColor("#10131A"))
        val darkBg = Color.rgb((Color.red(bg) * 0.16f).toInt(), (Color.green(bg) * 0.16f).toInt(), (Color.blue(bg) * 0.18f).toInt())
        canvas.drawColor(darkBg)

        val pad = min(width, height) * 0.055f
        val gap = min(width, height) * 0.018f
        val availW = width - pad * 2f - gap * (cols - 1)
        val availH = height - pad * 2f - gap * (rows - 1)
        val cell = min(availW / cols.coerceAtLeast(1), availH / rows.coerceAtLeast(1))
        val gridW = cell * cols + gap * (cols - 1)
        val gridH = cell * rows + gap * (rows - 1)
        val ox = (width - gridW) / 2f
        val oy = (height - gridH) / 2f

        tiles.forEach { tile ->
            val idx = tile.row * cols + tile.col
            val cx = ox + tile.col * (cell + gap) + cell / 2f
            val cy = oy + tile.row * (cell + gap) + cell / 2f
            val wave = sin(phase + idx * 0.65f).toFloat()

            var scale = 1f
            var rotDeg = 0f
            var colorShift = 0
            when (motionStyle) {
                com.example.data.model.KineticMotionStyle.PULSE -> {
                    scale = (1f + 0.06f * wave + beatEnergy * 0.10f).coerceIn(0.84f, 1.14f)
                }
                com.example.data.model.KineticMotionStyle.ROTATE -> {
                    rotDeg = (phase * 57.2958f / 4f) * (if (idx % 2 == 0) 1f else -1f)
                    scale = 0.96f + beatEnergy * 0.07f
                }
                com.example.data.model.KineticMotionStyle.RIPPLE -> {
                    val dist = tile.row + tile.col
                    scale = (0.95f + 0.08f * sin(phase * 2f - dist * 0.7f) + beatEnergy * 0.06f).coerceIn(0.82f, 1.14f)
                }
                com.example.data.model.KineticMotionStyle.SHUFFLE -> {
                    colorShift = ((phase / (2f * PI.toFloat())) * 4f + tile.row).toInt()
                    scale = 1f + beatEnergy * 0.07f
                }
            }

            canvas.save()
            canvas.translate(cx, cy)
            if (rotDeg != 0f) canvas.rotate(rotDeg)
            if (scale != 1f) canvas.scale(scale, scale)
            val rect = RectF(-cell / 2f, -cell / 2f, cell / 2f, cell / 2f)
            drawStamp(
                canvas = canvas,
                bounds = rect,
                tile = tile,
                perforated = perforated,
                customPalette = customPalette,
                postmarkStyle = postmarkStyle,
                paperGrain = paperGrain,
                colorShiftOffset = colorShift
            )
            canvas.restore()
        }
    }

    fun renderSingleStampBitmap(
        tile: StampTile,
        perforated: Boolean,
        customPalette: StampPalette? = null,
        postmarkStyle: PostmarkStyle = PostmarkStyle.NONE,
        paperGrain: Float = 0f
    ): Bitmap {
        val size = 720
        val pad = 48f
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#10131A"))
        drawStamp(
            canvas = canvas,
            bounds = RectF(pad, pad, size - pad, size - pad),
            tile = tile,
            perforated = perforated,
            customPalette = customPalette,
            postmarkStyle = postmarkStyle,
            paperGrain = paperGrain
        )
        return bitmap
    }

    /**
     * Generates a crisp US Letter (612×792 pt) printable stamp & sticker sheet PDF
     * with dashed scissor cut lines, corner registration marks, and edition header.
     */
    suspend fun saveStampSheetPdf(
        context: Context,
        tiles: List<StampTile>,
        rows: Int,
        cols: Int,
        perforated: Boolean,
        paletteId: String,
        masterSeed: String,
        customPalette: StampPalette?,
        postmarkStyle: PostmarkStyle,
        paperGrain: Float
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val pageW = 612
            val pageH = 792
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            canvas.drawColor(Color.WHITE)

            // Header bar
            val palette = paletteById(paletteId, customPalette)
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1A1F28")
                textSize = 13f
                isFakeBoldText = true
                letterSpacing = 0.08f
            }
            canvas.drawText("PIXELDECK · PRINTABLE STAMP SHEET", 42f, 44f, headerPaint)
            headerPaint.textAlign = Paint.Align.RIGHT
            headerPaint.textSize = 10f
            headerPaint.color = Color.parseColor("#5B6576")
            canvas.drawText("${palette.name.uppercase()} · SEED: $masterSeed (${cols}×${rows})", pageW - 42f, 44f, headerPaint)

            // Thin divider
            val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(115, 90, 98, 112)
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
                pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
            }
            canvas.drawLine(42f, 54f, pageW - 42f, 54f, cutPaint)

            // Layout stamps with generous scissor margins
            val availW = pageW - 84f
            val availH = pageH - 126f
            val gap = 14f
            val tileSize = min(
                (availW - gap * (cols - 1)) / cols.coerceAtLeast(1),
                (availH - gap * (rows - 1)) / rows.coerceAtLeast(1)
            )
            val gridW = cols * tileSize + (cols - 1) * gap
            val gridH = rows * tileSize + (rows - 1) * gap
            val startX = (pageW - gridW) / 2f
            val startY = 74f + (availH - gridH) / 2f

            tiles.forEach { tile ->
                val l = startX + tile.col * (tileSize + gap)
                val t = startY + tile.row * (tileSize + gap)
                val rect = RectF(l, t, l + tileSize, t + tileSize)
                // Dashed scissor cut guide around each stamp
                val guide = RectF(l - 4f, t - 4f, l + tileSize + 4f, t + tileSize + 4f)
                canvas.drawRect(guide, cutPaint)
                drawStamp(
                    canvas = canvas,
                    bounds = rect,
                    tile = tile,
                    perforated = perforated,
                    customPalette = customPalette,
                    postmarkStyle = postmarkStyle,
                    paperGrain = paperGrain
                )
            }

            // Corner crop registration marks
            val cropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                strokeWidth = 0.8f
            }
            val m = 24f
            val len = 14f
            canvas.drawLine(m, m, m + len, m, cropPaint)
            canvas.drawLine(m, m, m, m + len, cropPaint)
            canvas.drawLine(pageW - m, m, pageW - m - len, m, cropPaint)
            canvas.drawLine(pageW - m, m, pageW - m, m + len, cropPaint)
            canvas.drawLine(m, pageH - m, m + len, pageH - m, cropPaint)
            canvas.drawLine(m, pageH - m, m, pageH - m - len, cropPaint)
            canvas.drawLine(pageW - m, pageH - m, pageW - m - len, pageH - m, cropPaint)
            canvas.drawLine(pageW - m, pageH - m, pageW - m, pageH - m - len, cropPaint)

            // Footer
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6D7788")
                textSize = 8.5f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Print at 100% scale · Cut along dashed lines · PixelDeck Studio", pageW / 2f, pageH - 28f, footerPaint)

            doc.finishPage(page)

            val safe = masterSeed.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "mosaic" }
            val fileName = "stamps_${safe}_${System.currentTimeMillis()}.pdf"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/PixelDeck")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Files.getContentUri("external")
            }
            val uri = resolver.insert(collection, values) ?: error("Could not create MediaStore PDF entry.")
            resolver.openOutputStream(uri)?.use { out ->
                doc.writeTo(out)
            } ?: error("Could not write PDF output stream.")
            doc.close()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            fileName
        }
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
