package com.example.ui.motionfx

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.model.FxParticleStyle
import com.example.data.model.MotionFxLayerState
import com.example.data.model.interpolateKeyframes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

object MotionFxRenderer {

    private fun parseColorSafe(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

    /** Deterministic pseudo-random in 0f..1f */
    private fun hash01(seed: Int): Float {
        var x = seed * 374761393 + 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    fun renderFrameBitmap(
        source: Bitmap?,
        layer: MotionFxLayerState,
        progress: Float,
        beatKick: Float = 0f,
        beatMid: Float = 0f,
        size: Int = 512
    ): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        drawFrame(canvas, size, size, source, layer, progress, beatKick, beatMid)
        return out
    }

    fun drawFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        source: Bitmap?,
        layer: MotionFxLayerState,
        progress: Float,
        beatKick: Float = 0f,
        beatMid: Float = 0f
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val p = progress.coerceIn(0f, 1f)
        val accentInt = parseColorSafe(layer.accentColorHex, Color.parseColor("#4DE1FF"))
        val titleInt = parseColorSafe(layer.titleColorHex, Color.WHITE)
        val kick = if (layer.beatReactive) beatKick.coerceIn(0f, 1f) else 0f
        val mid = if (layer.beatReactive) beatMid.coerceIn(0f, 1f) else 0f

        // Background stage wash
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.45f, max(w, h) * 0.78f,
                blend(Color.parseColor("#111728"), accentInt, 0.16f + kick * 0.12f),
                Color.parseColor("#06080E"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Interpolate active keyframes + audio bounce
        val sample = interpolateKeyframes(layer.keyframes, p)
        val effectiveScale = (sample.scale + kick * 0.08f).coerceIn(0.25f, 2.5f)
        val effectiveGlow = (layer.halationGlow + sample.glow * 0.5f + kick * 0.25f).coerceIn(0f, 1f)
        val effectiveAlpha = (sample.opacity * 255f).toInt().coerceIn(0, 255)
        val jitterAmp = (layer.vhsJitter + kick * 0.1f) * w * 0.025f
        val jitterX = if (layer.vhsJitter > 0.01f) (hash01((p * 120f).toInt() + 17) - 0.5f) * 2f * jitterAmp else 0f
        val jitterY = if (layer.vhsJitter > 0.01f) (hash01((p * 120f).toInt() + 53) - 0.5f) * jitterAmp else 0f

        val cx = w * 0.5f + sample.posX * w + jitterX
        val cy = h * 0.5f + sample.posY * h + jitterY

        // 1. Base Visual Layer with Keyframe Transform & Optional Chromatic RGB Split
        if (source != null && !source.isRecycled) {
            val baseDst = fitCenterRect(source.width, source.height, w * 0.92f, h * 0.92f)
            val splitPx = (layer.chromaticSplit + mid * 0.18f) * w * 0.028f

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(sample.rotation)
            canvas.scale(effectiveScale, effectiveScale)

            if (splitPx > 0.5f) {
                // Red channel offset left
                val rPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                    alpha = (effectiveAlpha * 0.55f).toInt()
                    colorFilter = ColorMatrixColorFilter(
                        ColorMatrix(
                            floatArrayOf(
                                1f, 0f, 0f, 0f, 0f,
                                0f, 0.12f, 0f, 0f, 0f,
                                0f, 0f, 0.12f, 0f, 0f,
                                0f, 0f, 0f, 1f, 0f
                            )
                        )
                    )
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                }
                val bPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                    alpha = (effectiveAlpha * 0.55f).toInt()
                    colorFilter = ColorMatrixColorFilter(
                        ColorMatrix(
                            floatArrayOf(
                                0.12f, 0f, 0f, 0f, 0f,
                                0f, 0.3f, 0f, 0f, 0f,
                                0f, 0f, 1f, 0f, 0f,
                                0f, 0f, 0f, 1f, 0f
                            )
                        )
                    )
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                }
                val mainPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                    alpha = effectiveAlpha
                }
                canvas.drawBitmap(source, null, baseDst, mainPaint)
                canvas.drawBitmap(source, null, RectF(baseDst).apply { offset(-splitPx, 0f) }, rPaint)
                canvas.drawBitmap(source, null, RectF(baseDst).apply { offset(splitPx, 0f) }, bPaint)
            } else {
                val mainPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                    alpha = effectiveAlpha
                }
                canvas.drawBitmap(source, null, baseDst, mainPaint)
            }
            canvas.restore()
        } else {
            // Geometric placeholder frame if no source imported yet
            drawFallbackGrid(canvas, w, h, p, accentInt)
        }

        // 2. Halation Glow bloom wash
        if (effectiveGlow > 0.02f) {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, max(w, h) * 0.55f,
                    Color.argb((effectiveGlow * 105f).toInt().coerceIn(0, 140), Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w, h, glowPaint)
        }

        // 3. Particle Emitter Layer
        if (layer.particleStyle != FxParticleStyle.NONE && layer.particleAmount > 0.02f) {
            drawParticles(canvas, w, h, p, layer.particleStyle, layer.particleAmount, accentInt, titleInt)
        }

        // 4. Kinetic Typography Overlay
        if (layer.showTitleOverlay && (layer.titleText.isNotBlank() || layer.subtitleText.isNotBlank())) {
            val barH = h * 0.24f
            val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, h - barH * 1.4f, 0f, h,
                    Color.TRANSPARENT,
                    Color.argb(180, 6, 8, 14),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, h - barH * 1.4f, w, h, gradPaint)

            val bob = sin(p * 2f * PI.toFloat()) * h * 0.01f
            val textScale = 1f + kick * 0.06f
            canvas.save()
            canvas.translate(w * 0.5f, h * 0.80f + bob)
            canvas.scale(textScale, textScale)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = titleInt
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = w * 0.088f
                letterSpacing = 0.09f
                setShadowLayer(w * 0.022f, 0f, 2f, Color.argb(190, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
            }
            if (layer.titleText.isNotBlank()) {
                canvas.drawText(layer.titleText.uppercase(), 0f, 0f, titlePaint)
            }

            if (layer.subtitleText.isNotBlank()) {
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentInt
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.MONOSPACE
                    textSize = w * 0.032f
                    letterSpacing = 0.22f
                }
                canvas.drawText(layer.subtitleText.uppercase(), 0f, w * 0.055f, subPaint)
            }
            canvas.restore()
        }

        // 5. CRT Scanlines + VHS rolling bar
        if (layer.scanlines > 0.02f) {
            val lineAlpha = (layer.scanlines * 95f).toInt().coerceIn(0, 120)
            val linePaint = Paint().apply {
                color = Color.argb(lineAlpha, 0, 0, 0)
                strokeWidth = max(1f, h / 220f)
            }
            val step = max(3f, h / 95f)
            var y = 0f
            while (y < h) {
                canvas.drawLine(0f, y, w, y, linePaint)
                y += step
            }
        }

        if (layer.vhsJitter > 0.04f) {
            val rollY = (p * h * 1.4f) % h
            val bandPaint = Paint().apply {
                shader = LinearGradient(
                    0f, rollY - h * 0.04f, 0f, rollY + h * 0.04f,
                    intArrayOf(Color.TRANSPARENT, Color.argb((layer.vhsJitter * 70f).toInt(), 255, 255, 255), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, rollY - h * 0.04f, w, rollY + h * 0.04f, bandPaint)
        }

        // 6. Optical Vignette
        if (layer.vignette > 0.02f) {
            val vAlpha = (layer.vignette * 195f).toInt().coerceIn(0, 220)
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.5f, h * 0.5f, max(w, h) * 0.72f,
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(vAlpha, 0, 0, 0)),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w, h, vigPaint)
        }
    }

    private fun drawParticles(
        canvas: Canvas,
        w: Float,
        h: Float,
        progress: Float,
        style: FxParticleStyle,
        amount: Float,
        accentInt: Int,
        titleInt: Int
    ) {
        val count = (12 + amount * 52f).toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until count) {
            val rx = hash01(i * 31 + 7)
            val ry = hash01(i * 47 + 19)
            val speed = 0.5f + hash01(i * 13 + 3) * 1.4f
            val sizeBase = max(2f, w * (0.005f + hash01(i * 23 + 11) * 0.011f))

            when (style) {
                FxParticleStyle.DUST -> {
                    val x = ((rx + sin((progress + rx) * 2f * PI.toFloat()) * 0.03f) % 1f + 1f) % 1f * w
                    val y = ((ry - progress * speed * 0.25f) % 1f + 1f) % 1f * h
                    val twinkle = (0.35f + 0.65f * sin((progress * speed + ry) * 2f * PI.toFloat()))
                    paint.color = Color.argb((twinkle * 160f).toInt().coerceIn(20, 210), 255, 248, 224)
                    canvas.drawCircle(x, y, sizeBase, paint)
                }
                FxParticleStyle.SPARKS -> {
                    val x = ((rx + cos((progress * speed + rx) * 2f * PI.toFloat()) * 0.05f) % 1f + 1f) % 1f * w
                    val y = ((ry - progress * speed) % 1f + 1f) % 1f * h
                    paint.color = if (i % 2 == 0) accentInt else Color.parseColor("#FFB84D")
                    paint.alpha = (110 + hash01(i * 5 + 1) * 145).toInt()
                    canvas.drawCircle(x, y, sizeBase * 1.1f, paint)
                }
                FxParticleStyle.SNOW -> {
                    val x = ((rx + sin((progress * speed + ry) * 2f * PI.toFloat()) * 0.04f) % 1f + 1f) % 1f * w
                    val y = ((ry + progress * speed) % 1f + 1f) % 1f * h
                    paint.color = Color.argb(190, 240, 248, 255)
                    canvas.drawCircle(x, y, sizeBase * 1.05f, paint)
                }
                FxParticleStyle.CONFETTI -> {
                    val x = ((rx + sin((progress * speed + ry) * 4f * PI.toFloat()) * 0.06f) % 1f + 1f) % 1f * w
                    val y = ((ry + progress * speed) % 1f + 1f) % 1f * h
                    val palette = intArrayOf(accentInt, titleInt, Color.parseColor("#FF6B6B"), Color.parseColor("#FFD166"))
                    paint.color = palette[i % palette.size]
                    canvas.save()
                    canvas.translate(x, y)
                    canvas.rotate(progress * 360f * speed + i * 37f)
                    canvas.drawRect(-sizeBase, -sizeBase * 0.5f, sizeBase, sizeBase * 0.5f, paint)
                    canvas.restore()
                }
                FxParticleStyle.NONE -> Unit
            }
        }
    }

    private fun drawFallbackGrid(canvas: Canvas, w: Float, h: Float, p: Float, accent: Int) {
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, Color.red(accent), Color.green(accent), Color.blue(accent))
            strokeWidth = 2f
        }
        val steps = 8
        for (i in 0..steps) {
            val x = w * i / steps
            val y = h * i / steps
            canvas.drawLine(x, 0f, x, h, gridPaint)
            canvas.drawLine(0f, y, w, y, gridPaint)
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = accent
            strokeWidth = w * 0.01f
        }
        val r = w * (0.18f + 0.04f * sin(p * 2f * PI.toFloat()))
        canvas.drawCircle(w * 0.5f, h * 0.48f, r, ringPaint)
    }

    private fun fitCenterRect(srcW: Int, srcH: Int, maxW: Float, maxH: Float): RectF {
        val safeW = srcW.coerceAtLeast(1).toFloat()
        val safeH = srcH.coerceAtLeast(1).toFloat()
        val scale = minOf(maxW / safeW, maxH / safeH)
        val drawW = safeW * scale
        val drawH = safeH * scale
        return RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f)
    }

    private fun blend(a: Int, b: Int, f: Float): Int {
        val t = f.coerceIn(0f, 1f)
        val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt()
        val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt()
        val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
        return Color.rgb(r, g, bl)
    }

    /** Unused import guard helper */
    @Suppress("unused")
    private fun unusedRectCheck(): Rect = Rect()
}
