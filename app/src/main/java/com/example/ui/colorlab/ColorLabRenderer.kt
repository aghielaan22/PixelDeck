package com.example.ui.colorlab

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.ColorGrade
import com.example.data.model.SeededRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

data class RgbHistogramData(
    val r: FloatArray = FloatArray(32),
    val g: FloatArray = FloatArray(32),
    val b: FloatArray = FloatArray(32)
)

/**
 * Pure on-device Lightroom-style ColorMatrix + shader overlay grading renderer.
 * Supports real-time preview rendering, Before/After comparison, RGB Histogram calculation,
 * and full-resolution MediaStore PNG export.
 */
object ColorLabRenderer {

    fun buildColorMatrix(grade: ColorGrade): ColorMatrix {
        // 1. Saturation
        val satMatrix = ColorMatrix().apply {
            setSaturation((1f + grade.saturation).coerceIn(0f, 2.2f))
        }

        // 2. Exposure + Contrast + Highlights/Shadows lift
        val expScale = 1f + grade.exposure * 0.65f
        val con = 1f + grade.contrast * 0.72f
        val conOffset = (-0.5f * con + 0.5f) * 255f
        val shadowLift = grade.shadows * 38f
        val highlightBoost = grade.highlights * 22f
        val scale = (con * expScale + highlightBoost * 0.008f).coerceIn(0.25f, 3.0f)
        val translate = (conOffset + shadowLift).coerceIn(-140f, 140f)

        // 3. Warmth (R vs B) & Tint (G vs M)
        val rGain = (1f + grade.warmth * 0.24f + grade.tint * 0.12f).coerceIn(0.4f, 1.8f)
        val gGain = (1f - grade.tint * 0.22f).coerceIn(0.4f, 1.8f)
        val bGain = (1f - grade.warmth * 0.24f + grade.tint * 0.12f).coerceIn(0.4f, 1.8f)

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                scale * rGain, 0f, 0f, 0f, translate,
                0f, scale * gGain, 0f, 0f, translate,
                0f, 0f, scale * bGain, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(toneMatrix)
        return satMatrix
    }

    fun renderGradedBitmap(source: Bitmap, grade: ColorGrade, maxDim: Int = 960): Bitmap {
        val largest = max(source.width, source.height).coerceAtLeast(1)
        val scale = if (largest > maxDim) maxDim.toFloat() / largest.toFloat() else 1f
        val outW = (source.width * scale).toInt().coerceAtLeast(1)
        val outH = (source.height * scale).toInt().coerceAtLeast(1)

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val dst = RectF(0f, 0f, outW.toFloat(), outH.toFloat())

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(grade))
        }
        canvas.drawBitmap(source, null, dst, paint)

        // Split-tone color wash (soft screen/overlay tint)
        if (grade.splitToneStrength > 0.01f) {
            val toneInt = runCatching { Color.parseColor(grade.splitToneHex) }.getOrDefault(Color.TRANSPARENT)
            if (toneInt != Color.TRANSPARENT) {
                val wash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(
                        (grade.splitToneStrength * 255f).toInt().coerceIn(0, 120),
                        Color.red(toneInt), Color.green(toneInt), Color.blue(toneInt)
                    )
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                }
                canvas.drawRect(dst, wash)
            }
        }

        // CRT / Halation Glow (soft blurred bright bloom + subtle scanline shimmer)
        if (grade.crtGlow > 0.02f) {
            val smallW = (outW / 8).coerceAtLeast(8)
            val smallH = (outH / 8).coerceAtLeast(8)
            val glowSrc = Bitmap.createScaledBitmap(out, smallW, smallH, true)
            val glowPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (grade.crtGlow * 135f).toInt().coerceIn(0, 160)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            }
            canvas.drawBitmap(glowSrc, null, dst, glowPaint)
            glowSrc.recycle()

            val scanPaint = Paint().apply {
                color = Color.argb((grade.crtGlow * 55f).toInt().coerceIn(0, 75), 0, 0, 0)
                strokeWidth = 1.2f
            }
            var y = 0f
            while (y < outH) {
                canvas.drawLine(0f, y, outW.toFloat(), y, scanPaint)
                y += 4f
            }
        }

        // Film Grain overlay (deterministic micro-speck texture)
        if (grade.grain > 0.02f) {
            val rng = SeededRandom(42019L)
            val count = ((outW * outH) / 95 * grade.grain).toInt().coerceIn(0, 9000)
            val lightPaint = Paint().apply {
                color = Color.argb((grade.grain * 62f).toInt().coerceIn(0, 80), 255, 250, 240)
            }
            val darkPaint = Paint().apply {
                color = Color.argb((grade.grain * 58f).toInt().coerceIn(0, 72), 18, 16, 14)
            }
            val dotSize = max(1f, min(outW, outH) / 380f)
            for (i in 0 until count) {
                val x = rng.nextFloat() * outW
                val y = rng.nextFloat() * outH
                canvas.drawRect(x, y, x + dotSize, y + dotSize, if (i % 2 == 0) lightPaint else darkPaint)
            }
        }

        // Vignette lens falloff
        if (grade.vignette > 0.02f) {
            val radius = max(outW, outH) * 0.72f
            val vPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    outW / 2f, outH / 2f, radius,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb((grade.vignette * 70f).toInt(), 0, 0, 0),
                        Color.argb((grade.vignette * 215f).toInt().coerceIn(0, 235), 0, 0, 0)
                    ),
                    floatArrayOf(0.45f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(dst, vPaint)
        }

        return out
    }

    fun computeHistogram(bitmap: Bitmap): RgbHistogramData {
        val bins = 32
        val rBins = IntArray(bins)
        val gBins = IntArray(bins)
        val bBins = IntArray(bins)
        val sample = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
        val pixels = IntArray(64 * 64)
        sample.getPixels(pixels, 0, 64, 0, 0, 64, 64)
        sample.recycle()

        for (px in pixels) {
            rBins[(Color.red(px) * (bins - 1)) / 255]++
            gBins[(Color.green(px) * (bins - 1)) / 255]++
            bBins[(Color.blue(px) * (bins - 1)) / 255]++
        }
        val maxVal = max(max(rBins.maxOrNull() ?: 1, gBins.maxOrNull() ?: 1), bBins.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
        return RgbHistogramData(
            r = FloatArray(bins) { rBins[it] / maxVal },
            g = FloatArray(bins) { gBins[it] / maxVal },
            b = FloatArray(bins) { bBins[it] / maxVal }
        )
    }

    suspend fun savePngToPictures(context: Context, bitmap: Bitmap, title: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safe = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "colorlab" }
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
                val uri = resolver.insert(collection, values) ?: error("Could not create MediaStore image.")
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: error("Could not write graded PNG.")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                fileName
            }
        }
}
