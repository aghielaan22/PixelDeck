package com.example.ui.voxel

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.data.model.VoxelBox
import com.example.data.model.VoxelLightingMood
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure android.graphics.Canvas 3D voxel renderer used for:
 * - Offscreen crisp Saved Vault thumbnails
 * - 30fps looping turntable MP4 video exports
 */
object VoxelCanvasRenderer {

    private data class V3(val x: Float, val y: Float, val z: Float)

    private data class FaceDraw(
        val depth: Float,
        val pts: FloatArray, // x0,y0,x1,y1,x2,y2,x3,y3
        val fill: Int,
        val edge: Int?,
        val glow: Boolean
    )

    fun renderThumbnail(
        boxes: List<VoxelBox>,
        mood: VoxelLightingMood = VoxelLightingMood.STUDIO,
        size: Int = 256
    ): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawFrame(
            canvas = canvas,
            width = size,
            height = size,
            boxes = boxes,
            mood = mood,
            yaw = 0.68f,
            pitch = 0.44f,
            explodeAmount = 0f,
            showWireframe = true
        )
        return bmp
    }

    fun drawFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        boxes: List<VoxelBox>,
        mood: VoxelLightingMood,
        yaw: Float,
        pitch: Float = 0.44f,
        explodeAmount: Float = 0f,
        showWireframe: Boolean = true,
        zoom: Float = 1f,
        pulseScale: Float = 1f
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val bgInt = parseColor(mood.bgHex, Color.parseColor("#0D1321"))
        val keyInt = parseColor(mood.keyHex, Color.WHITE)
        val rimInt = parseColor(mood.rimHex, Color.parseColor("#5B9DFF"))
        val skyInt = parseColor(mood.hemiSkyHex, Color.parseColor("#6EA8FE"))
        val groundInt = parseColor(mood.hemiGroundHex, Color.parseColor("#1B2435"))

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.46f, max(w, h) * 0.7f,
                blend(bgInt, rimInt, 0.2f), bgInt, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        if (boxes.isEmpty()) return

        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        boxes.forEach { b ->
            val hx = b.w.coerceAtLeast(1) / 2f
            val hy = b.h.coerceAtLeast(1) / 2f
            val hz = b.d.coerceAtLeast(1) / 2f
            minX = min(minX, b.x - hx); maxX = max(maxX, b.x + hx)
            minY = min(minY, b.y - hy); maxY = max(maxY, b.y + hy)
            minZ = min(minZ, b.z - hz); maxZ = max(maxZ, b.z + hz)
        }
        val cx = (minX + maxX) / 2f
        val cy = (minY + maxY) / 2f
        val cz = (minZ + maxZ) / 2f
        val span = max(max(maxX - minX, maxY - minY), maxZ - minZ).coerceAtLeast(6f)
        val floorY = minY - cy - 1.15f

        val cosY = cos(yaw); val sinY = sin(yaw)
        val cosP = cos(pitch); val sinP = sin(pitch)
        val scX = w / 2f; val scY = h * 0.53f
        val baseScale = (min(w, h) * 0.58f / span) * zoom * pulseScale
        val camDist = span * 2.4f

        fun toCam(wx: Float, wy: Float, wz: Float): V3 {
            val rx = wx * cosY + wz * sinY
            val rz0 = -wx * sinY + wz * cosY
            val ry = wy * cosP - rz0 * sinP
            val rz = wy * sinP + rz0 * cosP
            return V3(rx, ry, rz)
        }

        fun proj(c: V3): Pair<Float, Float> {
            val p = camDist / (camDist + c.z).coerceAtLeast(camDist * 0.25f)
            return (scX + c.x * baseScale * p) to (scY - c.y * baseScale * p)
        }

        // Studio floor grid
        val gridHalf = span * 0.7f
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(skyInt, 44)
            strokeWidth = 1.2f
        }
        for (i in -5..5) {
            val pos = (i / 5f) * gridHalf
            val a1 = proj(toCam(-gridHalf, floorY, pos)); val b1 = proj(toCam(gridHalf, floorY, pos))
            canvas.drawLine(a1.first, a1.second, b1.first, b1.second, gridPaint)
            val a2 = proj(toCam(pos, floorY, -gridHalf)); val b2 = proj(toCam(pos, floorY, gridHalf))
            canvas.drawLine(a2.first, a2.second, b2.first, b2.second, gridPaint)
        }

        val keyLen = sqrt(0.55f * 0.55f + 0.78f * 0.78f + 0.42f * 0.42f)
        val keyDir = V3(0.55f / keyLen, 0.78f / keyLen, 0.42f / keyLen)
        val spread = explodeAmount.coerceIn(0f, 1f) * span * 0.42f

        val faces = ArrayList<FaceDraw>(boxes.size * 3)
        val faceDefs = arrayOf(
            intArrayOf(4, 5, 6, 7) to V3(0f, 0f, 1f),
            intArrayOf(1, 0, 3, 2) to V3(0f, 0f, -1f),
            intArrayOf(5, 1, 2, 6) to V3(1f, 0f, 0f),
            intArrayOf(0, 4, 7, 3) to V3(-1f, 0f, 0f),
            intArrayOf(7, 6, 2, 3) to V3(0f, 1f, 0f),
            intArrayOf(0, 1, 5, 4) to V3(0f, -1f, 0f)
        )

        boxes.forEach { b ->
            val baseCol = parseColor(b.colorHex, Color.parseColor("#5B9DFF"))
            var ox = b.x - cx; var oy = b.y - cy; var oz = b.z - cz
            if (spread > 0f) {
                val len = sqrt(ox * ox + oy * oy + oz * oz).coerceAtLeast(0.5f)
                ox += (ox / len) * spread
                oy += (oy / len) * spread
                oz += (oz / len) * spread
            }
            val hx = b.w.coerceAtLeast(1) / 2f
            val hy = b.h.coerceAtLeast(1) / 2f
            val hz = b.d.coerceAtLeast(1) / 2f

            val verts = arrayOf(
                toCam(ox - hx, oy - hy, oz - hz),
                toCam(ox + hx, oy - hy, oz - hz),
                toCam(ox + hx, oy + hy, oz - hz),
                toCam(ox - hx, oy + hy, oz - hz),
                toCam(ox - hx, oy - hy, oz + hz),
                toCam(ox + hx, oy - hy, oz + hz),
                toCam(ox + hx, oy + hy, oz + hz),
                toCam(ox - hx, oy + hy, oz + hz)
            )

            faceDefs.forEach { (idx, n) ->
                val cn = toCam(n.x, n.y, n.z)
                // Back-face cull faces pointing away from camera
                if (cn.z >= 0f) return@forEach
                val v0 = verts[idx[0]]; val v1 = verts[idx[1]]
                val v2 = verts[idx[2]]; val v3 = verts[idx[3]]
                val depth = (v0.z + v1.z + v2.z + v3.z) * 0.25f

                val ndl = max(0f, n.x * keyDir.x + n.y * keyDir.y + n.z * keyDir.z)
                val hemi = (n.y * 0.5f + 0.5f)
                val hemiTint = blend(groundInt, skyInt, hemi)
                var shaded = blend(baseCol, hemiTint, 0.18f)
                shaded = scaleBrightness(shaded, 0.52f + ndl * 0.56f)
                shaded = blend(shaded, keyInt, ndl * 0.14f)
                if (b.glow) shaded = blend(shaded, Color.WHITE, 0.25f)

                val p0 = proj(v0); val p1 = proj(v1); val p2 = proj(v2); val p3 = proj(v3)
                faces.add(
                    FaceDraw(
                        depth = depth,
                        pts = floatArrayOf(p0.first, p0.second, p1.first, p1.second, p2.first, p2.second, p3.first, p3.second),
                        fill = shaded,
                        edge = if (showWireframe) withAlpha(Color.BLACK, 60) else null,
                        glow = b.glow
                    )
                )
            }
        }

        // Painter's algorithm sort (far -> near)
        faces.sortByDescending { it.depth }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val path = Path()
        faces.forEach { f ->
            path.reset()
            path.moveTo(f.pts[0], f.pts[1])
            path.lineTo(f.pts[2], f.pts[3])
            path.lineTo(f.pts[4], f.pts[5])
            path.lineTo(f.pts[6], f.pts[7])
            path.close()
            fillPaint.color = f.fill
            canvas.drawPath(path, fillPaint)
            if (f.edge != null) {
                strokePaint.color = f.edge
                canvas.drawPath(path, strokePaint)
            }
        }
    }

    private fun parseColor(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun blend(a: Int, b: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * f).toInt().coerceIn(0, 255)
        val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * f).toInt().coerceIn(0, 255)
        val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, bl)
    }

    private fun scaleBrightness(c: Int, factor: Float): Int {
        val r = (Color.red(c) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(c) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(c) * factor).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }
}
