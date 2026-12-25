package com.example.ui.reelcut

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.model.ReelClip
import com.example.data.model.ReelTransition
import com.example.data.model.resolveReelMoment
import com.example.data.model.totalReelDuration
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

object ReelCutRenderer {

    fun drawTimelineFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        clips: List<ReelClip>,
        timeSec: Float,
        beatBpm: Int,
        showWaveformOverlay: Boolean = false
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawColor(Color.parseColor("#070A0F"))

        val moment = resolveReelMoment(clips, timeSec)
        if (moment == null) {
            drawEmptyMonitor(canvas, w, h)
            return
        }

        val current = moment.clip
        val prev = moment.prevClip
        val tp = moment.transitionProgress
        val lp = moment.localProgress

        // Subtle Ken Burns push inside each clip for cinematic flow
        val kenBurnsScale = 1.0f + lp * 0.055f

        when {
            prev == null || tp >= 0.999f || current.transitionIn == ReelTransition.CUT -> {
                drawClipBitmap(canvas, current.bitmap, w, h, kenBurnsScale, offsetX = 0f, alpha = 255)
            }
            current.transitionIn == ReelTransition.CROSSFADE -> {
                val smooth = tp * tp * (3f - 2f * tp)
                drawClipBitmap(canvas, prev.bitmap, w, h, 1.055f, offsetX = 0f, alpha = ((1f - smooth) * 255f).toInt().coerceIn(0, 255))
                drawClipBitmap(canvas, current.bitmap, w, h, kenBurnsScale, offsetX = 0f, alpha = (smooth * 255f).toInt().coerceIn(0, 255))
            }
            current.transitionIn == ReelTransition.SLIDE -> {
                val smooth = tp * tp * (3f - 2f * tp)
                drawClipBitmap(canvas, prev.bitmap, w, h, 1.04f, offsetX = -w * smooth, alpha = 255)
                drawClipBitmap(canvas, current.bitmap, w, h, kenBurnsScale, offsetX = w * (1f - smooth), alpha = 255)
            }
            current.transitionIn == ReelTransition.ZOOM_PUNCH -> {
                val smooth = tp * tp * (3f - 2f * tp)
                val punchScale = 1.38f - 0.38f * smooth
                if (smooth < 0.45f) {
                    drawClipBitmap(canvas, prev.bitmap, w, h, 1.05f + smooth * 0.45f, offsetX = 0f, alpha = ((1f - smooth / 0.45f) * 255f).toInt().coerceIn(0, 255))
                }
                drawClipBitmap(canvas, current.bitmap, w, h, punchScale, offsetX = 0f, alpha = (smooth * 255f).toInt().coerceIn(0, 255))
            }
            current.transitionIn == ReelTransition.GLITCH_FLASH -> {
                val jitter = (1f - tp) * w * 0.06f * sin(tp * 40f)
                val targetBmp = if (tp < 0.35f) prev.bitmap else current.bitmap
                drawClipBitmap(canvas, targetBmp, w, h, kenBurnsScale, offsetX = jitter, alpha = 255)
                val flashAlpha = ((1f - tp) * 165f).toInt().coerceIn(0, 180)
                canvas.drawColor(Color.argb(flashAlpha, 255, 255, 255))
            }
        }

        // Caption Overlay Track
        if (current.caption.isNotBlank()) {
            val barH = h * 0.16f
            val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, h - barH * 1.6f, 0f, h,
                    Color.TRANSPARENT, Color.argb(195, 6, 8, 14), Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, h - barH * 1.6f, w, h, gradPaint)

            val accentInt = runCatching { Color.parseColor(current.accentHex) }.getOrDefault(Color.parseColor("#4DE1FF"))
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = w * 0.056f
                setShadowLayer(8f, 0f, 2f, Color.argb(200, 0, 0, 0))
            }
            val pillW = minOf(w * 0.88f, textPaint.measureText(current.caption) + w * 0.09f)
            val pillTop = h * 0.81f
            val pillH = w * 0.095f
            val pillRect = RectF((w - pillW) / 2f, pillTop, (w + pillW) / 2f, pillTop + pillH)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 10, 14, 24) }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(170, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt))
            }
            canvas.drawRoundRect(pillRect, pillH * 0.35f, pillH * 0.35f, bgPaint)
            canvas.drawRoundRect(pillRect, pillH * 0.35f, pillH * 0.35f, strokePaint)
            canvas.drawText(current.caption, w / 2f, pillRect.centerY() + textPaint.textSize * 0.34f, textPaint)
        }

        // Subtle live beat equalizer bar along top edge during exported reels
        if (showWaveformOverlay) {
            val beatFreq = beatBpm.coerceIn(60, 200) / 60f
            val barCount = 24
            val barW = w / barCount
            val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(165, 77, 225, 255) }
            for (i in 0 until barCount) {
                val pulse = abs(sin((timeSec * beatFreq * PI + i * 0.55).toDouble())).toFloat()
                val bh = max(3f, h * 0.045f * pulse)
                canvas.drawRect(i * barW + 2f, 0f, (i + 1) * barW - 2f, bh, eqPaint)
            }
        }

        // Bottom thin progress ribbon
        val total = totalReelDuration(clips).coerceAtLeast(0.01f)
        val progW = w * (timeSec / total).coerceIn(0f, 1f)
        val ribbonBg = Paint().apply { color = Color.argb(90, 255, 255, 255) }
        val ribbonFg = Paint().apply { color = Color.parseColor("#4DE1FF") }
        canvas.drawRect(0f, h - 5f, w, h, ribbonBg)
        canvas.drawRect(0f, h - 5f, progW, h, ribbonFg)
    }

    private fun drawClipBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        w: Float,
        h: Float,
        scale: Float,
        offsetX: Float,
        alpha: Int
    ) {
        if (bitmap.isRecycled || alpha <= 0) return
        val bw = bitmap.width.coerceAtLeast(1).toFloat()
        val bh = bitmap.height.coerceAtLeast(1).toFloat()
        val cover = maxOf(w / bw, h / bh) * scale
        val drawW = bw * cover
        val drawH = bh * cover
        val left = (w - drawW) / 2f + offsetX
        val top = (h - drawH) / 2f
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            this.alpha = alpha
        }
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), paint)
    }

    private fun drawEmptyMonitor(canvas: Canvas, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A96AD")
            textAlign = Paint.Align.CENTER
            textSize = w * 0.045f
        }
        canvas.drawText("Add clips below to build your reel", w / 2f, h / 2f, paint)
    }
}
